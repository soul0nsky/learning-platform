package ru.mifi.learning.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.dto.CourseOfStudent;
import ru.mifi.learning.dto.EnrollmentResponse;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.ProgressResponse;
import ru.mifi.learning.dto.StudentInCourse;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.CertificateIssuedEvent;
import ru.mifi.learning.event.StudentEnrolledEvent;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.support.AbstractEnrollmentIT;
import ru.mifi.learning.support.TestData;

@RecordApplicationEvents
class EnrollmentServiceIT extends AbstractEnrollmentIT {

  @Autowired EnrollmentService enrollmentService;
  @Autowired ProgressService progressService;
  @Autowired EntityManagerFactory entityManagerFactory;
  @Autowired ApplicationEvents applicationEvents;
  @MockitoSpyBean EnrollmentRepository spiedEnrollmentRepository;

  User teacher;
  User student;
  Course course;

  @BeforeEach
  void setUp() {
    teacher = saveUser(Role.TEACHER);
    student = saveUser(Role.STUDENT);
    course = saveCourse(teacher, 1, 2);
  }

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  @Test
  @DisplayName("запись публикует StudentEnrolledEvent")
  void enrollStudent_publishesEvent() {
    // arrange
    authenticateAs(student);

    // act
    EnrollmentResponse response = enrollmentService.enrollStudent(course.getId(), null);

    // assert
    assertThat(applicationEvents.stream(StudentEnrolledEvent.class))
        .singleElement()
        .satisfies(
            event -> {
              assertThat(event.enrollmentId()).isEqualTo(response.id());
              assertThat(event.studentId()).isEqualTo(student.getId());
              assertThat(event.courseId()).isEqualTo(course.getId());
              assertThat(event.courseTitle()).isEqualTo(course.getTitle());
            });
  }

  @Test
  @DisplayName("дубль мимо проверки сервиса отсекает ограничение БД: код ALREADY_ENROLLED")
  void saveAndFlush_duplicate_violatesUniqueConstraint() {
    // arrange
    enroll(student, course);

    // act + assert
    assertThatThrownBy(
            () -> enrollmentRepository.saveAndFlush(TestData.enrollment(student, course)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            failure ->
                assertThat(ConstraintErrorCodes.codeFor(failure)).isEqualTo("ALREADY_ENROLLED"));
  }

  @Test
  @DisplayName("проверка сервиса пропустила дубль: ограничение БД даёт 409 ALREADY_ENROLLED")
  void enroll_serviceCheckBypassed_returns409ViaConstraint() throws Exception {
    // arrange
    enroll(student, course);
    doReturn(false).when(spiedEnrollmentRepository).existsByStudentIdAndCourseId(any(), any());

    // act + assert
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_ENROLLED"));
    assertThat(enrollmentRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("пять одновременных записей одного студента: ровно одна успешная, остальные 409")
  void enroll_concurrentRequests_createExactlyOneEnrollment() throws Exception {
    // arrange
    int threads = 5;
    CountDownLatch start = new CountDownLatch(1);
    ExecutorService executor = Executors.newFixedThreadPool(threads);
    List<Future<Integer>> results = new ArrayList<>();
    for (int i = 0; i < threads; i++) {
      results.add(
          executor.submit(
              () -> {
                start.await();
                return mockMvc
                    .perform(
                        post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
                    .andReturn()
                    .getResponse()
                    .getStatus();
              }));
    }

    // act
    start.countDown();
    List<Integer> statuses = new ArrayList<>();
    for (Future<Integer> result : results) {
      statuses.add(result.get());
    }
    executor.shutdown();

    // assert
    assertThat(statuses).filteredOn(code -> code == 201).hasSize(1);
    assertThat(statuses).filteredOn(code -> code == 409).hasSize(threads - 1);
    assertThat(enrollmentRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName(
      "список студентов - не больше двух запросов к БД, число запросов не растёт со студентами")
  void students_listQueryCount_doesNotGrowWithStudents() {
    // arrange
    authenticateAs(teacher);
    fillCourse(course, 3);
    PageRequest firstPage = PageRequest.of(0, 2);
    statistics().clear();
    enrollmentRepository.findStudentsOfCourse(course.getId(), firstPage);
    long repositoryStatements = statistics().getPrepareStatementCount();
    statistics().clear();
    PageResponse<StudentInCourse> small = enrollmentService.students(course.getId(), firstPage);
    long smallStatements = statistics().getPrepareStatementCount();
    fillCourse(course, 7);

    // act
    statistics().clear();
    PageResponse<StudentInCourse> large = enrollmentService.students(course.getId(), firstPage);
    long largeStatements = statistics().getPrepareStatementCount();

    // assert: страница + count = 2; сервис добавляет поиск курса
    assertThat(repositoryStatements).isLessThanOrEqualTo(2);
    assertThat(small.totalElements()).isEqualTo(3);
    assertThat(large.totalElements()).isEqualTo(10);
    assertThat(smallStatements).isEqualTo(3);
    assertThat(largeStatements).isEqualTo(smallStatements);
  }

  @Test
  @DisplayName("список курсов студента - не больше двух запросов, не растёт с числом курсов")
  void courses_ofStudentQueryCount_doesNotGrowWithCourses() {
    // arrange
    authenticateAs(student);
    for (int i = 0; i < 3; i++) {
      enroll(student, saveCourse(teacher, 1, 2));
    }
    PageRequest firstPage = PageRequest.of(0, 2);
    statistics().clear();
    enrollmentRepository.findCoursesOfStudent(
        student.getId(), List.of(EnrollmentStatus.values()), firstPage);
    long repositoryStatements = statistics().getPrepareStatementCount();
    statistics().clear();
    PageResponse<CourseOfStudent> small =
        enrollmentService.coursesOf(student.getId(), null, firstPage);
    long smallStatements = statistics().getPrepareStatementCount();
    for (int i = 0; i < 6; i++) {
      enroll(student, saveCourse(teacher, 1, 2));
    }

    // act
    statistics().clear();
    PageResponse<CourseOfStudent> large =
        enrollmentService.coursesOf(student.getId(), null, firstPage);
    long largeStatements = statistics().getPrepareStatementCount();

    // assert: страница + count = 2; сервис добавляет проверку существования пользователя
    assertThat(repositoryStatements).isLessThanOrEqualTo(2);
    assertThat(small.totalElements()).isEqualTo(3);
    assertThat(large.totalElements()).isEqualTo(9);
    assertThat(largeStatements).isEqualTo(smallStatements);
  }

  @Test
  @DisplayName(
      "повторная отметка урока на уровне сервиса не создаёт дубля и возвращает тот же прогресс")
  void completeLesson_twice_keepsSingleProgressRow() {
    // arrange
    Enrollment enrollment = enroll(student, course);
    Long lessonId = lessonsOf(course).get(0).getId();
    authenticateAs(student);

    // act
    ProgressResponse first = progressService.completeLesson(enrollment.getId(), lessonId);
    ProgressResponse second = progressService.completeLesson(enrollment.getId(), lessonId);

    // assert
    assertThat(second).isEqualTo(first);
    assertThat(progressRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("сертификат без попыток тестов получает итоговую оценку 100 и публикует событие")
  void issueCertificate_noQuizAttempts_finalScore100() {
    // arrange
    Enrollment enrollment = enrollAndComplete(student, course, lessonsOf(course));
    authenticateAs(teacher);

    // act
    CertificateResponse certificate = progressService.issueCertificate(enrollment.getId());

    // assert
    assertThat(certificate.finalScorePercent()).isEqualTo(100);
    assertThat(certificate.code()).isNotNull();
    assertThat(applicationEvents.stream(CertificateIssuedEvent.class))
        .singleElement()
        .satisfies(
            event -> {
              assertThat(event.certificateId()).isEqualTo(certificate.id());
              assertThat(event.studentId()).isEqualTo(student.getId());
              assertThat(event.courseId()).isEqualTo(course.getId());
              assertThat(event.code()).isEqualTo(certificate.code());
            });
  }

  @Test
  @DisplayName("итоговая оценка - среднее лучших попыток по тестам курса")
  void issueCertificate_withQuizAttempts_averagesBestAttempts() {
    // arrange
    Course twoModules = saveCourse(teacher, 2, 1);
    Quiz first = addQuiz(twoModules.getId(), 0);
    Quiz second = addQuiz(twoModules.getId(), 1);
    recordAttempt(first, student, 1, 40);
    recordAttempt(first, student, 2, 80);
    recordAttempt(second, student, 1, 60);
    Enrollment enrollment = enrollAndComplete(student, twoModules, lessonsOf(twoModules));
    authenticateAs(teacher);

    // act
    CertificateResponse certificate = progressService.issueCertificate(enrollment.getId());

    // assert: (80 + 60) / 2
    assertThat(certificate.finalScorePercent()).isEqualTo(70);
  }

  @Test
  @DisplayName("курс без уроков не считается пройденным: COURSE_NOT_FINISHED")
  void issueCertificate_courseWithoutLessons_throwsNotFinished() {
    // arrange
    Course empty = saveCourse(teacher, 0, 0);
    Enrollment enrollment = enroll(student, empty);
    authenticateAs(teacher);

    // act + assert
    assertThatThrownBy(() -> progressService.issueCertificate(enrollment.getId()))
        .isInstanceOfSatisfying(
            ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("COURSE_NOT_FINISHED"));
  }

  private void fillCourse(Course target, int students) {
    for (int i = 0; i < students; i++) {
      Enrollment enrollment = enroll(saveUser(Role.STUDENT), target);
      complete(enrollment, lessonsOf(target).get(0));
    }
  }
}
