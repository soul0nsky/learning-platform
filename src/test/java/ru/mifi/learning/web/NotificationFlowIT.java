package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.StudentEnrolledEvent;
import ru.mifi.learning.repository.AssignmentRepository;

/** События доменных операций порождают уведомления в той же транзакции. */
class NotificationFlowIT extends QuizIntegrationTest {

  @Autowired AssignmentRepository assignmentRepository;
  @Autowired ApplicationEventPublisher publisher;

  private User enrolledStudentOnCourse() {
    User user = saveUser(Role.STUDENT);
    enroll(user, course);
    return user;
  }

  private List<String> messagesOf(User recipient, String type) {
    return jdbcTemplate.queryForList(
        "select message from notifications where user_id = ? and type = ?",
        String.class,
        recipient.getId(),
        type);
  }

  private long countOf(String type) {
    return jdbcTemplate.queryForObject(
        "select count(*) from notifications where type = ?", Long.class, type);
  }

  @Test
  @DisplayName("запись на курс: студент получает ENROLLED с названием курса")
  void enroll_createsEnrolledNotification() throws Exception {
    // act
    mockMvc
        .perform(
            withJson(post("/api/courses/{id}/enrollments", course.getId()), asUser(outsider), ""))
        .andExpect(status().isCreated());

    // assert
    assertThat(messagesOf(outsider, "ENROLLED"))
        .containsExactly("Вы записаны на курс «" + course.getTitle() + "»");
  }

  @Test
  @DisplayName("новое задание: уведомление получают все записанные на курс, остальные нет")
  void assignmentCreated_notifiesAllEnrolledStudents() throws Exception {
    // arrange
    User second = enrolledStudentOnCourse();
    Long lessonId = lessonRepository.findAll().get(0).getId();

    // act
    mockMvc
        .perform(
            withJson(
                post("/api/lessons/{id}/assignments", lessonId),
                asUser(teacher),
                "{\"title\":\"Essay\",\"maxScore\":10}"))
        .andExpect(status().isCreated());

    // assert
    assertThat(countOf("ASSIGNMENT_CREATED")).isEqualTo(2);
    assertThat(messagesOf(student, "ASSIGNMENT_CREATED"))
        .singleElement()
        .asString()
        .contains("Essay");
    assertThat(messagesOf(second, "ASSIGNMENT_CREATED")).hasSize(1);
    assertThat(messagesOf(outsider, "ASSIGNMENT_CREATED")).isEmpty();
  }

  @Test
  @DisplayName("оценка решения: студент получает SUBMISSION_GRADED с баллом")
  void grade_createsSubmissionGradedNotification() throws Exception {
    // arrange
    Long assignmentId = assignmentRepository.findAll().get(0).getId();
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId),
                asUser(student),
                "{\"content\":\"my solution\"}"))
        .andExpect(status().isCreated());
    Long submissionId = submissionRepository.findAll().get(0).getId();

    // act
    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId), asUser(teacher), "{\"score\":85}"))
        .andExpect(status().isOk());

    // assert
    assertThat(messagesOf(student, "SUBMISSION_GRADED"))
        .singleElement()
        .asString()
        .contains("85 из 100");
  }

  @Test
  @DisplayName("тест пройден: студент получает QUIZ_PASSED с процентом")
  void quizPassed_createsNotification() throws Exception {
    // act
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(student), allCorrectBody()))
        .andExpect(status().isCreated());

    // assert
    assertThat(messagesOf(student, "QUIZ_PASSED")).singleElement().asString().contains("100%");
  }

  @Test
  @DisplayName("тест не пройден: уведомления нет")
  void quizFailed_createsNoNotification() throws Exception {
    // act
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(student), allWrongBody()))
        .andExpect(status().isCreated());

    // assert
    assertThat(countOf("QUIZ_PASSED")).isZero();
  }

  @Test
  @DisplayName("выдача сертификата: студент получает CERTIFICATE_ISSUED с кодом")
  void certificate_createsNotification() throws Exception {
    // arrange
    Enrollment enrollment = enrollmentRepository.findAll().get(0);
    lessonRepository.findAll().forEach(lesson -> completeFirstLesson(enrollment, lesson.getId()));

    // act
    mockMvc
        .perform(
            post("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(teacher)))
        .andExpect(status().isCreated());

    // assert
    String code = jdbcTemplate.queryForObject("select code::text from certificates", String.class);
    assertThat(messagesOf(student, "CERTIFICATE_ISSUED")).singleElement().asString().contains(code);
  }

  @Test
  @DisplayName("исключение после publishEvent откатывает транзакцию вместе с уведомлением")
  void businessRollback_noNotification() {
    // arrange
    TransactionTemplate transaction = new TransactionTemplate(transactionManager);

    // act
    assertThatThrownBy(
            () ->
                transaction.executeWithoutResult(
                    status -> {
                      publisher.publishEvent(
                          new StudentEnrolledEvent(
                              1L, outsider.getId(), course.getId(), course.getTitle()));
                      throw new IllegalStateException("business failure");
                    }))
        .isInstanceOf(IllegalStateException.class);

    // assert
    assertThat(countOf("ENROLLED")).isZero();
  }
}
