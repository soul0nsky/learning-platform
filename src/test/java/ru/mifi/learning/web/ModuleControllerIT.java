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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;

class ModuleControllerIT extends CourseContentIntegrationTest {

  private long countRows(String table) {
    return jdbcTemplate.queryForObject("select count(*) from " + table, Long.class);
  }

  @Test
  @DisplayName("добавление модуля: 201, Location, по умолчанию модуль встаёт следом за последним")
  void addModule_asCourseTeacher_returns201WithDefaultOrder() throws Exception {
    // arrange
    Course course = courseWithLesson(teacher);

    // act + assert
    mockMvc
        .perform(
            withJson(
                post("/api/courses/{id}/modules", course.getId()),
                asUser(teacher),
                "{\"title\":\" Новый модуль \",\"description\":\"Описание\"}"))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(teacher)))
        .andExpect(header().string("Location", containsString("/api/modules/")))
        .andExpect(jsonPath("$.courseId").value(course.getId()))
        .andExpect(jsonPath("$.title").value("Новый модуль"))
        .andExpect(jsonPath("$.orderIndex").value(1));
  }

  @Test
  @DisplayName(
      "модуль: пустое название 400, курса нет 404, чужой преподаватель и студент 403, аноним 401")
  void addModule_invalidUnknownOrForbidden_returnsErrors() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);
    String body = "{\"title\":\"M\"}";

    // act + assert
    mockMvc
        .perform(withJson(post("/api/courses/{id}/modules", course.getId()), asUser(teacher), "{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("title")));
    mockMvc
        .perform(withJson(post("/api/courses/{id}/modules", 9999), asUser(teacher), body))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            withJson(post("/api/courses/{id}/modules", course.getId()), asUser(otherTeacher), body))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(withJson(post("/api/courses/{id}/modules", course.getId()), asUser(student), body))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/courses/{id}/modules", course.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("PATCH модуля меняет только переданные поля")
  void patchModule_partialUpdate_changesOnlyGivenFields() throws Exception {
    // arrange
    Course course = courseWithLesson(teacher);
    Long moduleId = lessonRepository.findAll().get(0).getModule().getId();

    // act + assert
    mockMvc
        .perform(
            withJson(
                patch("/api/modules/{id}", moduleId),
                asUser(admin),
                "{\"title\":\"Renamed\",\"orderIndex\":7}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Renamed"))
        .andExpect(jsonPath("$.orderIndex").value(7))
        .andExpect(jsonPath("$.courseId").value(course.getId()));
    mockMvc
        .perform(
            withJson(patch("/api/modules/{id}", moduleId), asUser(teacher), "{\"title\":\"\"}"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            withJson(
                patch("/api/modules/{id}", moduleId),
                asUser(teacher),
                "{\"orderIndex\":" + Integer.MAX_VALUE + "}"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(withJson(patch("/api/modules/{id}", 9999), asUser(teacher), "{}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("MODULE_NOT_FOUND"));
    mockMvc
        .perform(withJson(patch("/api/modules/{id}", moduleId), asUser(otherTeacher), "{}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("удаление модуля без данных студентов: 204, уроки и задания удалены каскадом")
  void deleteModule_withoutLearningData_cascadesLessons() throws Exception {
    // arrange
    courseWithLesson(teacher);
    Long moduleId = lessonRepository.findAll().get(0).getModule().getId();

    // act
    mockMvc
        .perform(delete("/api/modules/{id}", moduleId).with(asUser(teacher)))
        .andExpect(status().isNoContent());

    // assert
    org.assertj.core.api.Assertions.assertThat(countRows("modules")).isZero();
    org.assertj.core.api.Assertions.assertThat(countRows("lessons")).isZero();
    org.assertj.core.api.Assertions.assertThat(countRows("assignments")).isZero();
  }

  @Test
  @DisplayName("удаление модуля с прогрессом или решением: 409 HAS_LEARNING_DATA")
  void deleteModule_withProgressOrSubmission_returns409() throws Exception {
    // arrange
    Course withProgress = courseWithLesson(teacher);
    Enrollment enrollment = enroll(student, withProgress);
    Long lessonId = lessonRepository.findAll().get(0).getId();
    Long moduleId = lessonRepository.findAll().get(0).getModule().getId();
    completeFirstLesson(enrollment, lessonId);

    // act + assert: прогресс
    mockMvc
        .perform(delete("/api/modules/{id}", moduleId).with(asUser(teacher)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("HAS_LEARNING_DATA"));

    // arrange: остаётся только решение
    progressRepository.deleteAll();
    submitFirstAssignment(student, lessonId);

    // act + assert: решение
    mockMvc
        .perform(delete("/api/modules/{id}", moduleId).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("HAS_LEARNING_DATA"));
    mockMvc
        .perform(get("/api/courses/{id}", withProgress.getId()))
        .andExpect(jsonPath("$.modules.length()").value(1));
  }

  @Test
  @DisplayName("удаление модуля: нет модуля 404, студент 403")
  void deleteModule_unknownOrStudent_returns404And403() throws Exception {
    mockMvc
        .perform(delete("/api/modules/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(delete("/api/modules/{id}", 1).with(asUser(student)))
        .andExpect(status().isForbidden());
  }
}
