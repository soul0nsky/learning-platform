package ru.mifi.learning.support;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.LessonProgress;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.CertificateRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.LessonProgressRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;

/** Общие фабрики сценариев записи на курс: курсы с уроками, записи, прогресс, попытки тестов. */
public abstract class AbstractEnrollmentIT extends AbstractIntegrationTest {

  @Autowired protected EnrollmentRepository enrollmentRepository;
  @Autowired protected LessonProgressRepository progressRepository;
  @Autowired protected CertificateRepository certificateRepository;
  @Autowired protected QuizSubmissionRepository quizSubmissionRepository;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  /** Курс с {@code modules} модулями по {@code lessonsPerModule} уроков в каждом. */
  protected Course saveCourse(User teacher, int modules, int lessonsPerModule) {
    Category category = categoryRepository.save(TestData.category());
    return courseRepository.save(
        TestData.courseWithStructure(category, teacher, modules, lessonsPerModule));
  }

  protected static List<Lesson> lessonsOf(Course course) {
    return course.getModules().stream().flatMap(module -> module.getLessons().stream()).toList();
  }

  protected Enrollment enroll(User student, Course course) {
    return enrollmentRepository.save(TestData.enrollment(student, course));
  }

  protected void complete(Enrollment enrollment, Lesson lesson) {
    progressRepository.save(new LessonProgress(enrollment, lesson, Instant.now()));
  }

  /** Записывает студента и отмечает пройденными все указанные уроки. */
  protected Enrollment enrollAndComplete(User student, Course course, List<Lesson> lessons) {
    Enrollment enrollment = enroll(student, course);
    lessons.forEach(lesson -> complete(enrollment, lesson));
    return enrollment;
  }

  /** Создаёт тест в модуле курса с заданным порядковым номером. */
  protected Quiz addQuiz(Long courseId, int moduleIndex) {
    return new TransactionTemplate(transactionManager)
        .execute(
            status -> {
              Course course = courseRepository.findWithModulesById(courseId).orElseThrow();
              Quiz quiz = TestData.quizWithQuestions();
              course.getModules().get(moduleIndex).setQuiz(quiz);
              courseRepository.flush();
              return quiz;
            });
  }

  protected void recordAttempt(Quiz quiz, User student, int attemptNo, int percent) {
    quizSubmissionRepository.save(
        new QuizSubmission(
            quiz, student, attemptNo, percent, 100, percent, percent >= 60, Instant.now()));
  }

  /** Контекст безопасности для прямых вызовов сервиса (в MockMvc его задаёт {@code asUser}). */
  protected static void authenticateAs(User user) {
    Jwt jwt =
        Jwt.withTokenValue("test-token")
            .header("alg", "none")
            .subject(String.valueOf(user.getId()))
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(
            new JwtAuthenticationToken(
                jwt, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
  }
}
