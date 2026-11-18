package ru.mifi.learning.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.mifi.learning.dto.CoursePerformance;
import ru.mifi.learning.dto.CourseStats;
import ru.mifi.learning.dto.StudentPerformance;
import ru.mifi.learning.dto.TopStudent;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.support.AbstractEnrollmentIT;
import ru.mifi.learning.support.TestData;

/**
 * Данные собраны руками, каждое число посчитано в комментарии.
 *
 * <p>Курс: один модуль, два урока, у каждого по заданию (a1: максимум 100, a2: максимум 50), один
 * тест. Студенты: A, B, C.
 *
 * <pre>
 * записи:    A ACTIVE, B COMPLETED, C ACTIVE; enrolled 3, completed 1
 * отзывы:    A 5, B 4; (5 + 4) / 2 = 4.5
 * решения:   A: a1 GRADED 80/100 (80%), a2 GRADED 40/50 (80%), среднее 80
 *            B: a1 GRADED 90/100 (90%), a2 SUBMITTED, среднее 90
 *            C: a1 SUBMITTED, a2 GRADED 25/50 (50%), среднее 50
 *            pending = 2 (B-a2, C-a1), graded = 4
 * попытки:   A: 40, 70 (лучшая 70); B: 60 (лучшая 60); C: нет
 *            все попытки: (40 + 70 + 60) / 3 = 56.666..., округляется до 56.67
 * рейтинг:   A (80 + 70) / 2 = 75; B (90 + 60) / 2 = 75; C только задания = 50
 *            при равных 75 порядок по id: A, затем B
 * прогресс:  A прошёл урок 1 из 2 = 50 %
 * </pre>
 */
class AnalyticsServiceIT extends AbstractEnrollmentIT {

  @Autowired AnalyticsService analyticsService;
  @Autowired EntityManagerFactory entityManagerFactory;
  @Autowired CourseReviewRepository reviewRepository;
  @Autowired SubmissionRepository submissionRepository;

  User admin;
  User teacher;
  User studentA;
  User studentB;
  User studentC;
  Course course;

  @BeforeEach
  void setUp() {
    admin = saveUser(Role.ADMIN);
    teacher = saveUser(Role.TEACHER);
    studentA = saveUser(Role.STUDENT);
    studentB = saveUser(Role.STUDENT);
    studentC = saveUser(Role.STUDENT);
    course = saveCourse(teacher, 1, 2);
    List<Lesson> lessons = lessonsOf(course);
    Assignment a1 = lessons.get(0).getAssignments().get(0);
    Assignment a2 = lessons.get(1).getAssignments().get(0);
    jdbcTemplate.update("update assignments set max_score = 50 where id = ?", a2.getId());
    Quiz quiz = addQuiz(course.getId(), 0);

    enrollAndComplete(studentA, course, List.of(lessons.get(0)));
    Enrollment enrollmentB = enroll(studentB, course);
    enrollmentB.complete(Instant.now());
    enrollmentRepository.save(enrollmentB);
    enroll(studentC, course);

    reviewRepository.save(new CourseReview(course, studentA, 5, "great"));
    reviewRepository.save(new CourseReview(course, studentB, 4, "good"));

    graded(a1, studentA, 80);
    graded(a2, studentA, 40);
    graded(a1, studentB, 90);
    submissionRepository.save(TestData.submission(a2, studentB));
    submissionRepository.save(TestData.submission(a1, studentC));
    graded(a2, studentC, 25);

    recordAttempt(quiz, studentA, 1, 40);
    recordAttempt(quiz, studentA, 2, 70);
    recordAttempt(quiz, studentB, 1, 60);
  }

  private void graded(Assignment assignment, User student, int score) {
    Submission submission = TestData.submission(assignment, student);
    submission.grade(score, "ok", Instant.now());
    submissionRepository.save(submission);
  }

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  @Test
  @DisplayName("статистика курса: точные числа и два запроса (курс + агрегат)")
  void courseStats_manualData_returnsExactNumbersInTwoQueries() {
    // arrange
    authenticateAs(teacher);
    statistics().clear();

    // act
    CourseStats stats = analyticsService.courseStats(course.getId());
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(stats.enrolled()).isEqualTo(3);
    assertThat(stats.completed()).isEqualTo(1);
    assertThat(stats.avgRating()).isEqualTo(4.5);
    assertThat(stats.avgQuizPercent()).isEqualTo(56.67);
    assertThat(stats.submissionsPending()).isEqualTo(2);
    assertThat(stats.submissionsGraded()).isEqualTo(4);
    assertThat(queries).isEqualTo(2);
  }

  @Test
  @DisplayName("статистика пустого курса: счётчики 0, средние null")
  void courseStats_emptyCourse_returnsZerosAndNulls() {
    // arrange
    Course empty = saveCourse(teacher, 1, 1);
    authenticateAs(teacher);

    // act
    CourseStats stats = analyticsService.courseStats(empty.getId());

    // assert
    assertThat(stats).isEqualTo(new CourseStats(0, 0, null, null, 0, 0));
  }

  @Test
  @DisplayName("рейтинг: оценки считаются по формуле, при равенстве порядок по id, три запроса")
  void topStudents_manualData_returnsSortedRatingInThreeQueries() {
    // arrange
    authenticateAs(admin);
    statistics().clear();

    // act
    List<TopStudent> top = analyticsService.topStudents(course.getId(), 10);
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(top)
        .containsExactly(
            new TopStudent(studentA.getId(), studentA.getName(), 80.0, 70.0, 75.0),
            new TopStudent(studentB.getId(), studentB.getName(), 90.0, 60.0, 75.0),
            new TopStudent(studentC.getId(), studentC.getName(), 50.0, null, 50.0));
    assertThat(queries).isEqualTo(3); // курс, средние по заданиям, лучшие попытки тестов
  }

  @Test
  @DisplayName("рейтинг: limit обрезает список до лучшего студента")
  void topStudents_limitOne_returnsOnlyBest() {
    // arrange
    authenticateAs(teacher);

    // act
    List<TopStudent> top = analyticsService.topStudents(course.getId(), 1);

    // assert
    assertThat(top).extracting(TopStudent::studentId).containsExactly(studentA.getId());
  }

  @Test
  @DisplayName("рейтинг: записанный студент без решений и попыток не включается")
  void topStudents_enrolledWithoutResults_isExcluded() {
    // arrange
    authenticateAs(teacher);
    User idle = saveUser(Role.STUDENT);
    enroll(idle, course);

    // act
    List<TopStudent> top = analyticsService.topStudents(course.getId(), 10);

    // assert
    assertThat(top)
        .extracting(TopStudent::studentId)
        .containsExactly(studentA.getId(), studentB.getId(), studentC.getId());
  }

  @Test
  @DisplayName("отписавшийся студент не попадает ни в рейтинг, ни в статистику курса")
  void analytics_unenrolledStudent_isExcluded() {
    // arrange: у студента B оценённое и неоценённое решение и попытка теста
    authenticateAs(teacher);
    enrollmentRepository
        .findByStudentIdAndCourseId(studentB.getId(), course.getId())
        .ifPresent(enrollmentRepository::delete);

    // act
    List<TopStudent> top = analyticsService.topStudents(course.getId(), 10);
    CourseStats stats = analyticsService.courseStats(course.getId());

    // assert
    assertThat(top).extracting(TopStudent::studentId).doesNotContain(studentB.getId());
    assertThat(stats.submissionsGraded()).isEqualTo(3);
    assertThat(stats.submissionsPending()).isEqualTo(1);
    assertThat(stats.avgQuizPercent()).isEqualTo(55.0);
    assertThat(stats.avgRating()).isEqualTo(5.0); // отзыв B (4) больше не считается
  }

  @Test
  @DisplayName("успеваемость студента: два курса, три запроса, лучшие попытки и прогресс")
  void studentPerformance_twoCourses_returnsExactNumbersInThreeQueries() {
    // arrange
    Course second = saveCourse(teacher, 1, 1);
    enroll(studentA, second);
    authenticateAs(studentA);
    statistics().clear();

    // act
    StudentPerformance performance = analyticsService.studentPerformance(studentA.getId());
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(performance.studentId()).isEqualTo(studentA.getId());
    assertThat(performance.courses())
        .containsExactly(
            new CoursePerformance(
                second.getId(), second.getTitle(), EnrollmentStatus.ACTIVE, 0, null, null),
            new CoursePerformance(
                course.getId(), course.getTitle(), EnrollmentStatus.ACTIVE, 50, 80.0, 70.0));
    assertThat(queries).isEqualTo(3); // пользователь, курсы с прогрессом и заданиями, тесты
  }

  @Test
  @DisplayName("успеваемость студента без тестов: среднее по тестам null")
  void studentPerformance_studentWithoutAttempts_hasNullQuizAverage() {
    // arrange
    authenticateAs(studentC);

    // act
    StudentPerformance performance = analyticsService.studentPerformance(studentC.getId());

    // assert
    assertThat(performance.courses()).hasSize(1);
    assertThat(performance.courses().get(0).avgAssignmentPercent()).isEqualTo(50.0);
    assertThat(performance.courses().get(0).avgBestQuizPercent()).isNull();
  }

  @Test
  @DisplayName("успеваемость несуществующего пользователя для администратора - 404")
  void studentPerformance_unknownUser_throwsNotFound() {
    // arrange
    authenticateAs(admin);

    // act + assert
    assertThatThrownBy(() -> analyticsService.studentPerformance(999_999L))
        .isInstanceOf(NotFoundException.class);
  }
}
