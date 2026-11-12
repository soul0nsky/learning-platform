package ru.mifi.learning.web;

import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.LessonProgress;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.LessonProgressRepository;
import ru.mifi.learning.repository.LessonRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.repository.TagRepository;
import ru.mifi.learning.support.AbstractIntegrationTest;
import ru.mifi.learning.support.TestData;

/** Общая арранжировка тестов каталога: четыре пользователя, категория и фабрики курсов. */
abstract class CourseContentIntegrationTest extends AbstractIntegrationTest {

  @Autowired protected TagRepository tagRepository;
  @Autowired protected LessonRepository lessonRepository;
  @Autowired protected EnrollmentRepository enrollmentRepository;
  @Autowired protected LessonProgressRepository progressRepository;
  @Autowired protected SubmissionRepository submissionRepository;

  protected User admin;
  protected User teacher;
  protected User otherTeacher;
  protected User student;
  protected Category category;

  @BeforeEach
  void setUpUsers() {
    admin = saveUser(Role.ADMIN);
    teacher = saveUser(Role.TEACHER);
    otherTeacher = saveUser(Role.TEACHER);
    student = saveUser(Role.STUDENT);
    category = categoryRepository.save(TestData.category());
  }

  /** Курс без структуры, которым владеет {@code owner}. */
  protected Course emptyCourse(User owner) {
    return courseRepository.save(TestData.course(category, owner));
  }

  /** Курс с одним модулем и одним уроком (в уроке одно задание). */
  protected Course courseWithLesson(User owner) {
    return courseRepository.save(TestData.courseWithStructure(category, owner, 1, 1));
  }

  protected Enrollment enroll(User user, Course course) {
    return enrollmentRepository.save(TestData.enrollment(user, course));
  }

  /** Прогресс по первому уроку: запись создаётся в транзакции, чтобы достать ленивый урок. */
  protected void completeFirstLesson(Enrollment enrollment, Long lessonId) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status -> {
              Lesson lesson = lessonRepository.getReferenceById(lessonId);
              progressRepository.save(
                  new LessonProgress(
                      enrollmentRepository.getReferenceById(enrollment.getId()),
                      lesson,
                      Instant.parse("2026-11-03T10:00:00Z")));
            });
  }

  protected void submitFirstAssignment(User author, Long lessonId) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status -> {
              Lesson lesson = lessonRepository.getReferenceById(lessonId);
              submissionRepository.save(
                  TestData.submission(lesson.getAssignments().get(0), author));
            });
  }

  protected static MockHttpServletRequestBuilder withJson(
      MockHttpServletRequestBuilder request, RequestPostProcessor user, String body) {
    return request.with(user).contentType(MediaType.APPLICATION_JSON).content(body);
  }

  protected static long idOf(MvcResult result) throws Exception {
    return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
  }
}
