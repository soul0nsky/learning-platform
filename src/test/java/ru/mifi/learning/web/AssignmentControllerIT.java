package ru.mifi.learning.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Submission;

class AssignmentControllerIT extends AssignmentIntegrationTest {

  private static final String CREATE_BODY =
      """
      {"title":"Essay","description":"Write","dueDate":"2030-01-01T00:00:00Z","maxScore":50}""";

  @Test
  @DisplayName("создание задания: 201, Location, поля и максимум по умолчанию 100")
  void createAssignment_asCourseTeacher_returns201() throws Exception {
    mockMvc
        .perform(
            withJson(post("/api/lessons/{id}/assignments", lessonId), asUser(teacher), CREATE_BODY))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/api/assignments/")))
        .andExpect(jsonPath("$.lessonId").value(lessonId))
        .andExpect(jsonPath("$.title").value("Essay"))
        .andExpect(jsonPath("$.maxScore").value(50))
        .andExpect(jsonPath("$.dueDate").value("2030-01-01T00:00:00Z"));
    mockMvc
        .perform(
            withJson(
                post("/api/lessons/{id}/assignments", lessonId),
                asUser(admin),
                "{\"title\":\"No score\"}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.maxScore").value(100));
  }

  @Test
  @DisplayName(
      "создание задания: невалидное тело 400, урока нет 404, чужой преподаватель, студент 403, аноним 401")
  void createAssignment_invalidUnknownOrForbidden_returnsErrors() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/lessons/{id}/assignments", lessonId),
                asUser(teacher),
                "{\"title\":\"\",\"maxScore\":1001}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("title")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("maxScore")));
    mockMvc
        .perform(
            withJson(post("/api/lessons/{id}/assignments", 9999), asUser(teacher), CREATE_BODY))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("LESSON_NOT_FOUND"));
    mockMvc
        .perform(
            withJson(
                post("/api/lessons/{id}/assignments", lessonId), asUser(otherTeacher), CREATE_BODY))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(
            withJson(post("/api/lessons/{id}/assignments", lessonId), asUser(student), CREATE_BODY))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/lessons/{id}/assignments", lessonId)
                .contentType("application/json")
                .content(CREATE_BODY))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("задания урока: записанный студент видит список, незаписанный 403, урока нет 404")
  void listByLesson_byRole_returnsExpectedStatus() throws Exception {
    mockMvc
        .perform(get("/api/lessons/{id}/assignments", lessonId).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].id").value(assignmentId))
        .andExpect(jsonPath("$[0].lessonId").value(lessonId));
    mockMvc
        .perform(get("/api/lessons/{id}/assignments", lessonId).with(asUser(outsider)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    mockMvc
        .perform(get("/api/lessons/{id}/assignments", 9999).with(asUser(teacher)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("LESSON_NOT_FOUND"));
  }

  @Test
  @DisplayName(
      "чтение задания: записанный студент, преподаватель курса и админ 200; остальные 403; нет задания 404")
  void getAssignment_byRole_returnsExpectedStatus() throws Exception {
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(assignmentId))
        .andExpect(jsonPath("$.lessonId").value(lessonId));
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(teacher)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(outsider)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(get("/api/assignments/{id}", 9999).with(asUser(teacher)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("ASSIGNMENT_NOT_FOUND"));
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName(
      "PATCH задания меняет только присланные поля; чужой преподаватель 403, пустое название 400")
  void updateAssignment_partial_changesOnlyGivenFields() throws Exception {
    mockMvc
        .perform(
            withJson(
                patch("/api/assignments/{id}", assignmentId), asUser(teacher), "{\"maxScore\":10}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.maxScore").value(10))
        .andExpect(jsonPath("$.title").value("Assignment 0.0"));
    mockMvc
        .perform(
            withJson(
                patch("/api/assignments/{id}", assignmentId),
                asUser(otherTeacher),
                "{\"maxScore\":20}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            withJson(
                patch("/api/assignments/{id}", assignmentId),
                asUser(teacher),
                "{\"title\":\"  \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("title")));
    mockMvc
        .perform(
            withJson(patch("/api/assignments/{id}", 9999), asUser(teacher), "{\"maxScore\":20}"))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("максимум ниже выставленной оценки: 409 MAX_SCORE_BELOW_GRADES, не ниже 200")
  void patch_maxScoreBelowExistingGrade_returns409() throws Exception {
    // arrange
    Submission submission = saveSubmission(assignmentId, enrolledStudent());
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status ->
                submissionRepository
                    .findById(submission.getId())
                    .orElseThrow()
                    .grade(80, "ok", Instant.now()));

    // act + assert
    mockMvc
        .perform(
            withJson(
                patch("/api/assignments/{id}", assignmentId), asUser(teacher), "{\"maxScore\":50}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("MAX_SCORE_BELOW_GRADES"));
    mockMvc
        .perform(
            withJson(
                patch("/api/assignments/{id}", assignmentId), asUser(teacher), "{\"maxScore\":90}"))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("удаление задания без решений: 204, потом 404; чужой преподаватель и студент 403")
  void deleteAssignment_withoutSubmissions_returns204() throws Exception {
    mockMvc
        .perform(delete("/api/assignments/{id}", assignmentId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/assignments/{id}", assignmentId).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/assignments/{id}", assignmentId).with(asUser(teacher)))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(teacher)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("удаление задания с решениями: 409 HAS_LEARNING_DATA, задание и решение остаются")
  void deleteAssignment_withSubmissions_returns409() throws Exception {
    saveSubmission(assignmentId, student);

    mockMvc
        .perform(delete("/api/assignments/{id}", assignmentId).with(asUser(teacher)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("HAS_LEARNING_DATA"));
    mockMvc
        .perform(get("/api/assignments/{id}", assignmentId).with(asUser(teacher)))
        .andExpect(status().isOk());
  }
}
