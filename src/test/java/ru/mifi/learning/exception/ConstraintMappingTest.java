package ru.mifi.learning.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Certificate;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.LessonProgress;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.CertificateRepository;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.LessonProgressRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.repository.TagRepository;
import ru.mifi.learning.support.AbstractIntegrationTest;
import ru.mifi.learning.support.TestData;

/**
 * Каждое имя из карты {@link ConstraintErrorCodes} проверяется настоящим дублем в PostgreSQL: дубль
 * вставляется репозиторием мимо сервисной проверки, а исключение переводится тем же вызовом, что и
 * в {@code GlobalExceptionHandler}.
 */
class ConstraintMappingTest extends AbstractIntegrationTest {

  @Autowired TagRepository tagRepository;
  @Autowired EnrollmentRepository enrollmentRepository;
  @Autowired SubmissionRepository submissionRepository;
  @Autowired QuizSubmissionRepository quizSubmissionRepository;
  @Autowired CourseReviewRepository reviewRepository;
  @Autowired LessonProgressRepository lessonProgressRepository;
  @Autowired CertificateRepository certificateRepository;

  static Stream<Arguments> mappedConstraints() {
    return Stream.of(
        Arguments.of("uk_users_email", "EMAIL_TAKEN"),
        Arguments.of("uk_categories_name", "NAME_TAKEN"),
        Arguments.of("uk_tags_name", "NAME_TAKEN"),
        Arguments.of("uk_enrollment_student_course", "ALREADY_ENROLLED"),
        Arguments.of("uk_submission_assignment_student", "ALREADY_SUBMITTED"),
        Arguments.of("uk_quiz_submission_attempt", "ATTEMPT_CONFLICT"),
        Arguments.of("uk_course_review_student_course", "ALREADY_REVIEWED"));
  }

  static Stream<String> unmappedConstraints() {
    return Stream.of("uk_lesson_progress_enrollment_lesson", "uk_certificates_code");
  }

  @ParameterizedTest(name = "{0} -> {1}")
  @MethodSource("mappedConstraints")
  @DisplayName("дубль по именованному ограничению даёт его код ошибки")
  void codeFor_realDuplicate_returnsMappedCode(String constraint, String expectedCode) {
    // arrange
    ThrowingCallable duplicate = prepareDuplicate(constraint);

    // act
    Throwable failure = catchThrowable(duplicate);

    // assert
    assertThat(failure).isInstanceOf(DataIntegrityViolationException.class);
    assertThat(ConstraintErrorCodes.codeFor(failure)).isEqualTo(expectedCode);
  }

  @ParameterizedTest(name = "{0}")
  @MethodSource("unmappedConstraints")
  @DisplayName("дубль по ограничению без собственного кода даёт общий CONSTRAINT_VIOLATION")
  void codeFor_duplicateWithoutOwnCode_returnsUnknown(String constraint) {
    // arrange
    ThrowingCallable duplicate = prepareDuplicate(constraint);

    // act
    Throwable failure = catchThrowable(duplicate);

    // assert
    assertThat(failure).isInstanceOf(DataIntegrityViolationException.class);
    assertThat(ConstraintErrorCodes.codeFor(failure)).isEqualTo(ConstraintErrorCodes.UNKNOWN);
  }

  @Test
  @DisplayName("все имена с собственным кодом покрыты сценариями дублей этого класса")
  void mappedConstraints_coverEveryNamedCode() throws Exception {
    // arrange
    Set<String> covered =
        mappedConstraints().map(a -> (String) a.get()[0]).collect(Collectors.toSet());

    // act
    Set<String> withOwnCode =
        codes().entrySet().stream()
            .filter(e -> !ConstraintErrorCodes.UNKNOWN.equals(e.getValue()))
            .map(Map.Entry::getKey)
            .collect(Collectors.toSet());

    // assert
    assertThat(covered).isEqualTo(withOwnCode);
  }

  @Test
  @DisplayName("имена из ConstraintErrorCodes существуют в схеме как UNIQUE-ограничения")
  void constraintNames_existInSchema() throws Exception {
    // arrange
    Set<String> expected = codes().keySet();

    // act
    List<String> actual =
        jdbcTemplate.queryForList(
            "select conname from pg_constraint where contype = 'u'", String.class);

    // assert
    assertThat(actual).containsAll(expected);
  }

  @Test
  @DisplayName("цепочка причин без нарушения ограничения даёт общий CONSTRAINT_VIOLATION")
  void codeFor_noConstraintInCauseChain_returnsUnknown() {
    // arrange
    Throwable failure = new DataIntegrityViolationException("без причины");

    // act
    String code = ConstraintErrorCodes.codeFor(failure);

    // assert
    assertThat(code).isEqualTo(ConstraintErrorCodes.UNKNOWN);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, String> codes() throws Exception {
    Field field = ConstraintErrorCodes.class.getDeclaredField("CODES");
    field.setAccessible(true);
    return (Map<String, String>) field.get(null);
  }

  /** Вставляет первую строку и возвращает действие, вставляющее нарушающую ограничение вторую. */
  private ThrowingCallable prepareDuplicate(String constraint) {
    return switch (constraint) {
      case "uk_users_email" -> {
        userRepository.saveAndFlush(TestData.user("dup@example.com"));
        yield () -> userRepository.saveAndFlush(TestData.user("dup@example.com"));
      }
      case "uk_categories_name" -> {
        categoryRepository.saveAndFlush(new Category("Дубль"));
        yield () -> categoryRepository.saveAndFlush(new Category("Дубль"));
      }
      case "uk_tags_name" -> {
        tagRepository.saveAndFlush(new Tag("dup"));
        yield () -> tagRepository.saveAndFlush(new Tag("dup"));
      }
      case "uk_enrollment_student_course" -> {
        User student = saveUser(Role.STUDENT);
        Course course = courseWithQuiz(saveUser(Role.TEACHER));
        enrollmentRepository.saveAndFlush(TestData.enrollment(student, course));
        yield () -> enrollmentRepository.saveAndFlush(TestData.enrollment(student, course));
      }
      case "uk_submission_assignment_student" -> {
        User student = saveUser(Role.STUDENT);
        Assignment assignment =
            firstLesson(courseWithQuiz(saveUser(Role.TEACHER))).getAssignments().get(0);
        submissionRepository.saveAndFlush(TestData.submission(assignment, student));
        yield () -> submissionRepository.saveAndFlush(TestData.submission(assignment, student));
      }
      case "uk_quiz_submission_attempt" -> {
        User student = saveUser(Role.STUDENT);
        Quiz quiz = courseWithQuiz(saveUser(Role.TEACHER)).getModules().get(0).getQuiz();
        quizSubmissionRepository.saveAndFlush(attempt(quiz, student));
        yield () -> quizSubmissionRepository.saveAndFlush(attempt(quiz, student));
      }
      case "uk_course_review_student_course" -> {
        User student = saveUser(Role.STUDENT);
        Course course = courseWithQuiz(saveUser(Role.TEACHER));
        reviewRepository.saveAndFlush(new CourseReview(course, student, 5, "хорошо"));
        yield () -> reviewRepository.saveAndFlush(new CourseReview(course, student, 4, "ещё раз"));
      }
      case "uk_lesson_progress_enrollment_lesson" -> {
        Course course = courseWithQuiz(saveUser(Role.TEACHER));
        Enrollment enrollment =
            enrollmentRepository.saveAndFlush(TestData.enrollment(saveUser(Role.STUDENT), course));
        Lesson lesson = firstLesson(course);
        lessonProgressRepository.saveAndFlush(
            new LessonProgress(enrollment, lesson, Instant.now()));
        yield () ->
            lessonProgressRepository.saveAndFlush(
                new LessonProgress(enrollment, lesson, Instant.now()));
      }
      case "uk_certificates_code" -> {
        Course course = courseWithQuiz(saveUser(Role.TEACHER));
        Enrollment first =
            enrollmentRepository.saveAndFlush(TestData.enrollment(saveUser(Role.STUDENT), course));
        Enrollment second =
            enrollmentRepository.saveAndFlush(TestData.enrollment(saveUser(Role.STUDENT), course));
        UUID code = TestData.certificateCode();
        certificateRepository.saveAndFlush(new Certificate(first, code, Instant.now(), 100));
        yield () ->
            certificateRepository.saveAndFlush(new Certificate(second, code, Instant.now(), 100));
      }
      default -> throw new IllegalArgumentException("Нет сценария для " + constraint);
    };
  }

  /** Курс из одного модуля с уроком, заданием и тестом, сохранённый каскадом. */
  private Course courseWithQuiz(User teacher) {
    Category category = categoryRepository.save(TestData.category());
    Course course = TestData.courseWithStructure(category, teacher, 1, 1);
    CourseModule module = course.getModules().get(0);
    module.setQuiz(TestData.quizWithQuestions());
    return courseRepository.save(course);
  }

  private static Lesson firstLesson(Course course) {
    return course.getModules().get(0).getLessons().get(0);
  }

  private static QuizSubmission attempt(Quiz quiz, User student) {
    return new QuizSubmission(quiz, student, 1, 1, 2, 50, false, Instant.now());
  }
}
