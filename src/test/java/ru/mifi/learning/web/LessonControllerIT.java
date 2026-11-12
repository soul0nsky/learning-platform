package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Lesson;

class LessonControllerIT extends CourseContentIntegrationTest {

  Course course;
  Long moduleId;
  Long lessonId;

  @BeforeEach
  void setUpCourse() {
    course = courseWithLesson(teacher);
    Lesson lesson = lessonRepository.findAll().get(0);
    lessonId = lesson.getId();
    moduleId = lesson.getModule().getId();
  }

  @Test
  @DisplayName("добавление урока: 201, Location, ссылка на видео и индекс по умолчанию")
  void addLesson_asCourseTeacher_returns201() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/modules/{id}/lessons", moduleId),
                asUser(teacher),
                "{\"title\":\"Intro\",\"content\":\"Text\",\"videoUrl\":\"https://example.com/v\"}"))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/api/lessons/")))
        .andExpect(jsonPath("$.moduleId").value(moduleId))
        .andExpect(jsonPath("$.videoUrl").value("https://example.com/v"))
        .andExpect(jsonPath("$.orderIndex").value(1));
  }

  @Test
  @DisplayName("урок: невалидная ссылка 400, модуля нет 404, чужой преподаватель 403, студент 403")
  void addLesson_invalidUnknownOrForbidden_returnsErrors() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/modules/{id}/lessons", moduleId),
                asUser(teacher),
                "{\"title\":\"\",\"videoUrl\":\"not a url\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("title")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("videoUrl")));
    mockMvc
        .perform(
            withJson(post("/api/modules/{id}/lessons", 9999), asUser(teacher), "{\"title\":\"L\"}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("MODULE_NOT_FOUND"));
    mockMvc
        .perform(
            withJson(
                post("/api/modules/{id}/lessons", moduleId),
                asUser(otherTeacher),
                "{\"title\":\"L\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            withJson(
                post("/api/modules/{id}/lessons", moduleId), asUser(student), "{\"title\":\"L\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("урок читает аноним: 200; несуществующий: 404")
  void get_anonymous_returns200And404() throws Exception {
    mockMvc
        .perform(get("/api/lessons/{id}", lessonId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(lessonId))
        .andExpect(jsonPath("$.moduleId").value(moduleId));
    mockMvc
        .perform(get("/api/lessons/{id}", 9999))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("LESSON_NOT_FOUND"));
  }

  @Test
  @DisplayName("PATCH урока меняет только переданные поля; чужой преподаватель - 403")
  void patch_partialUpdate_changesOnlyGivenFields() throws Exception {
    mockMvc
        .perform(
            withJson(
                patch("/api/lessons/{id}", lessonId), asUser(teacher), "{\"content\":\"Updated\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content").value("Updated"))
        .andExpect(jsonPath("$.title").value("Lesson 0.0"));
    mockMvc
        .perform(withJson(patch("/api/lessons/{id}", lessonId), asUser(otherTeacher), "{}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(withJson(patch("/api/lessons/{id}", 9999), asUser(admin), "{}"))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("удаление урока без данных студентов: 204, его задания удалены, модуль остался")
  void delete_lessonWithoutLearningData_returns204() throws Exception {
    mockMvc
        .perform(delete("/api/lessons/{id}", lessonId).with(asUser(teacher)))
        .andExpect(status().isNoContent());

    assertThat(lessonRepository.count()).isZero();
    assertThat(jdbcTemplate.queryForObject("select count(*) from assignments", Long.class))
        .isZero();
    assertThat(jdbcTemplate.queryForObject("select count(*) from modules", Long.class))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("удаление урока с прогрессом или решением: 409 HAS_LEARNING_DATA")
  void delete_lessonWithProgressOrSubmission_returns409() throws Exception {
    // arrange
    completeFirstLesson(enroll(student, course), lessonId);

    // act + assert: прогресс
    mockMvc
        .perform(delete("/api/lessons/{id}", lessonId).with(asUser(teacher)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("HAS_LEARNING_DATA"));

    // arrange: остаётся только решение
    progressRepository.deleteAll();
    submitFirstAssignment(student, lessonId);

    // act + assert: решение
    mockMvc
        .perform(delete("/api/lessons/{id}", lessonId).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("HAS_LEARNING_DATA"));
  }

  @Test
  @DisplayName("удаление урока: нет урока 404, студент 403, аноним 401")
  void delete_unknownStudentOrAnonymous_returnsErrors() throws Exception {
    mockMvc
        .perform(delete("/api/lessons/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(delete("/api/lessons/{id}", lessonId).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc.perform(delete("/api/lessons/{id}", lessonId)).andExpect(status().isUnauthorized());
  }
}
