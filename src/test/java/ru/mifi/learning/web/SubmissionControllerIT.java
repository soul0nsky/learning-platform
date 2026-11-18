package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.TestData;

class SubmissionControllerIT extends AssignmentIntegrationTest {

  private static final String CONTENT = "{\"content\":\"my solution\"}";

  @Autowired EntityManagerFactory entityManagerFactory;

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  @Test
  @DisplayName("отправка решения записанным студентом: 201, статус SUBMITTED, без оценки")
  void submit_enrolledStudent_returns201() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(student), CONTENT))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(student)))
        .andExpect(jsonPath("$.assignmentId").value(assignmentId))
        .andExpect(jsonPath("$.assignmentTitle").value("Assignment 0.0"))
        .andExpect(jsonPath("$.studentId").value(student.getId()))
        .andExpect(jsonPath("$.studentName").value(student.getName()))
        .andExpect(jsonPath("$.content").value("my solution"))
        .andExpect(jsonPath("$.status").value("SUBMITTED"))
        .andExpect(jsonPath("$.late").value(false))
        .andExpect(jsonPath("$.score").doesNotExist());
  }

  @Test
  @DisplayName("повторная отправка того же задания: 409 ALREADY_SUBMITTED, решение одно")
  void submit_twice_returns409AlreadySubmitted() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(student), CONTENT))
        .andExpect(status().isCreated());

    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(student), CONTENT))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_SUBMITTED"));
    assertThat(submissionRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("студент не записан на курс: 403 NOT_ENROLLED, решение не создано")
  void submit_notEnrolled_returns403() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(outsider), CONTENT))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    assertThat(submissionRepository.count()).isZero();
  }

  @Test
  @DisplayName("отправка: преподаватель 403, аноним 401, пустой текст 400, задания нет 404")
  void submit_wrongRoleBlankOrUnknown_returnsErrors() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(teacher), CONTENT))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/assignments/{id}/submissions", assignmentId)
                .contentType("application/json")
                .content(CONTENT))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId),
                asUser(student),
                "{\"content\":\" \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("content")));
    mockMvc
        .perform(
            withJson(post("/api/assignments/{id}/submissions", 9999), asUser(student), CONTENT))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("ASSIGNMENT_NOT_FOUND"));
  }

  @Test
  @DisplayName("late: после срока true, до срока и без срока false")
  void submit_relativeToDueDate_setsLateFlag() throws Exception {
    User early = enrolledStudent();
    User noDeadline = enrolledStudent();
    setDueDate(assignmentId, Instant.now().minusSeconds(3600));
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(student), CONTENT))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.late").value(true));

    setDueDate(assignmentId, Instant.now().plusSeconds(3600));
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId), asUser(early), CONTENT))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.late").value(false));

    setDueDate(assignmentId, null);
    mockMvc
        .perform(
            withJson(
                post("/api/assignments/{id}/submissions", assignmentId),
                asUser(noDeadline),
                CONTENT))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.late").value(false));
  }

  @Test
  @DisplayName("оценка выше максимума задания: 400 SCORE_OUT_OF_RANGE, решение остаётся SUBMITTED")
  void grade_scoreAboveMax_returns400() throws Exception {
    Long submissionId = saveSubmission(assignmentId, student).getId();

    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId), asUser(teacher), "{\"score\":101}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("SCORE_OUT_OF_RANGE"));
    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId), asUser(teacher), "{\"score\":-1}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("score")));
    mockMvc
        .perform(withJson(patch("/api/submissions/{id}", submissionId), asUser(teacher), "{}"))
        .andExpect(status().isBadRequest());
    assertThat(submissionRepository.findById(submissionId).orElseThrow().getScore()).isNull();
  }

  @Test
  @DisplayName("оценка равная максимуму принимается: 200, GRADED, комментарий и время")
  void grade_scoreEqualsMax_returns200Graded() throws Exception {
    Long submissionId = saveSubmission(assignmentId, student).getId();

    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId),
                asUser(teacher),
                "{\"score\":100,\"feedback\":\"Great\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("GRADED"))
        .andExpect(jsonPath("$.score").value(100))
        .andExpect(jsonPath("$.feedback").value("Great"))
        .andExpect(jsonPath("$.gradedAt").exists())
        .andExpect(jsonPath("$.studentName").value(student.getName()));
  }

  @Test
  @DisplayName("оценка: чужой преподаватель и студент 403, решения нет 404, аноним 401")
  void grade_forbiddenUnknownOrAnonymous_returnsErrors() throws Exception {
    Long submissionId = saveSubmission(assignmentId, student).getId();

    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId),
                asUser(otherTeacher),
                "{\"score\":5}"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId), asUser(student), "{\"score\":5}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(withJson(patch("/api/submissions/{id}", 9999), asUser(teacher), "{\"score\":5}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("SUBMISSION_NOT_FOUND"));
    mockMvc
        .perform(
            patch("/api/submissions/{id}", submissionId)
                .contentType("application/json")
                .content("{\"score\":5}"))
        .andExpect(status().isUnauthorized());
    assertThat(submissionRepository.findById(submissionId).orElseThrow().getScore()).isNull();
  }

  @Test
  @DisplayName("решения задания видят только преподаватель курса и админ; фильтр по статусу")
  void listByAssignment_teacherOnly() throws Exception {
    User second = enrolledStudent();
    Long firstId = saveSubmission(assignmentId, student).getId();
    saveSubmission(assignmentId, second);
    mockMvc
        .perform(
            withJson(patch("/api/submissions/{id}", firstId), asUser(teacher), "{\"score\":70}"))
        .andExpect(status().isOk());

    mockMvc
        .perform(get("/api/assignments/{id}/submissions", assignmentId).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[*].studentName").value(hasItem(second.getName())));
    mockMvc
        .perform(get("/api/assignments/{id}/submissions", assignmentId).with(asUser(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            get("/api/assignments/{id}/submissions", assignmentId)
                .param("status", "GRADED")
                .with(asUser(teacher)))
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].score").value(70));
    mockMvc
        .perform(
            get("/api/assignments/{id}/submissions", assignmentId)
                .param("status", "SUBMITTED")
                .with(asUser(teacher)))
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].studentId").value(second.getId()));
    mockMvc
        .perform(
            get("/api/assignments/{id}/submissions", assignmentId)
                .param("status", "BOGUS")
                .with(asUser(teacher)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/assignments/{id}/submissions", assignmentId).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/assignments/{id}/submissions", assignmentId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/assignments/{id}/submissions", 9999).with(asUser(teacher)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName(
      "мои решения: студент видит только свои, чужой id 403, админ и 404 для несуществующего")
  void mySubmissions_onlyOwn() throws Exception {
    User other = enrolledStudent();
    saveSubmission(assignmentId, student);
    saveSubmission(assignmentId, other);

    mockMvc
        .perform(get("/api/users/{id}/submissions", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].studentId").value(student.getId()))
        .andExpect(jsonPath("$.content[0].assignmentTitle").value("Assignment 0.0"));
    mockMvc
        .perform(get("/api/users/{id}/submissions", other.getId()).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/users/{id}/submissions", other.getId()).with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content[0].studentId").value(other.getId()));
    mockMvc
        .perform(get("/api/users/{id}/submissions", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
    mockMvc
        .perform(get("/api/users/{id}/submissions", student.getId()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName(
      "список решений задания не зависит от их числа: запросов не больше трёх при пяти решениях")
  void listByAssignment_manySubmissions_usesConstantNumberOfQueries() throws Exception {
    for (int i = 0; i < 5; i++) {
      saveSubmission(assignmentId, enrolledStudent());
    }
    statistics().clear();

    mockMvc
        .perform(get("/api/assignments/{id}/submissions", assignmentId).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(5)));

    // Без fetch-графа было бы 1 (задание) + 1 (страница) + 5 (студенты) запросов.
    assertThat(statistics().getPrepareStatementCount()).isLessThanOrEqualTo(3);
  }

  @Test
  @DisplayName("мои решения не зависят от их числа: запросов не больше трёх при четырёх решениях")
  void mySubmissions_manySubmissions_usesConstantNumberOfQueries() throws Exception {
    Course big = courseRepository.save(TestData.courseWithStructure(category, teacher, 1, 4));
    enroll(student, big);
    assignmentRepository.findAll().stream()
        .filter(assignment -> !assignment.getId().equals(assignmentId))
        .forEach(assignment -> saveSubmission(assignment.getId(), student));
    statistics().clear();

    mockMvc
        .perform(get("/api/users/{id}/submissions", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(4)));

    // Без join fetch было бы 1 (пользователь) + 1 (страница) + 4 (задания) запросов.
    assertThat(statistics().getPrepareStatementCount()).isLessThanOrEqualTo(3);
  }

  @Test
  @DisplayName("GET решения: автор и преподаватель 200, посторонний 403, нет решения 404")
  void getSubmission_ownerOrTeacherOnly() throws Exception {
    Long id = saveSubmission(assignmentId, student).getId();
    mockMvc
        .perform(get("/api/submissions/{id}", id).with(asUser(student)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/submissions/{id}", id).with(asUser(teacher)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/submissions/{id}", id).with(asUser(outsider)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/submissions/{id}", 999_999).with(asUser(teacher)))
        .andExpect(status().isNotFound());
  }
}
