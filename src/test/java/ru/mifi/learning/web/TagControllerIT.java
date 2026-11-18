package ru.mifi.learning.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Tag;

class TagControllerIT extends CourseContentIntegrationTest {

  @Test
  @DisplayName("аноним читает теги по алфавиту")
  void list_anonymous_returnsSortedByName() throws Exception {
    // arrange
    tagRepository.save(new Tag("sql"));
    tagRepository.save(new Tag("java"));

    // act + assert
    mockMvc
        .perform(get("/api/tags"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].name").value(contains("java", "sql")));
  }

  @Test
  @DisplayName("преподаватель и администратор создают тег: 201 и Location")
  void create_asTeacherAndAdmin_returns201() throws Exception {
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\"jpa\"}"))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(teacher)))
        .andExpect(header().string("Location", containsString("/api/tags/")))
        .andExpect(jsonPath("$.name").value("jpa"));
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(admin), "{\"name\":\"orm\"}"))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("дубль тега: 409 NAME_TAKEN; пустое имя: 400; студент: 403; аноним: 401")
  void create_duplicateInvalidOrForbidden_returnsErrors() throws Exception {
    // arrange
    tagRepository.save(new Tag("jpa"));

    // act + assert
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\"jpa\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("NAME_TAKEN"));
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\" \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(student), "{\"name\":\"x\"}"))
        .andExpect(status().isForbidden());
    mockMvc.perform(post("/api/tags")).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("удаление тега снимает его с курсов, сами курсы остаются")
  void delete_tagUsedByCourse_detachesAndDeletes() throws Exception {
    // arrange
    Tag tag = tagRepository.save(new Tag("legacy"));
    Course course = emptyCourse(teacher);
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", course.getId()),
                asUser(teacher),
                "{\"tagIds\":[%d]}".formatted(tag.getId())))
        .andExpect(status().isOk());

    // act
    mockMvc
        .perform(delete("/api/tags/{id}", tag.getId()).with(asUser(teacher)))
        .andExpect(status().isNoContent());

    // assert
    mockMvc.perform(get("/api/tags")).andExpect(jsonPath("$.length()").value(0));
    mockMvc
        .perform(get("/api/courses/{id}", course.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tags.length()").value(0));
  }

  @Test
  @DisplayName("удаление тега: несуществующий - 404, студент - 403")
  void delete_unknownOrAsStudent_returns404And403() throws Exception {
    mockMvc
        .perform(delete("/api/tags/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("TAG_NOT_FOUND"));
    mockMvc
        .perform(delete("/api/tags/{id}", 1).with(asUser(student)))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("имя тега уникально без учёта регистра: java и JAVA, второй 409 NAME_TAKEN")
  void create_sameNameOtherCase_returns409() throws Exception {
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\"java\"}"))
        .andExpect(status().isCreated());

    mockMvc
        .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\"JAVA\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("NAME_TAKEN"));
  }

  @Test
  @DisplayName("GET тега открыт анониму, нет тега 404; имя с нулевым байтом даёт 400 INVALID_DATA")
  void getTagAndInvalidByte() throws Exception {
    String location =
        mockMvc
            .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\"orm\"}"))
            .andReturn()
            .getResponse()
            .getHeader("Location");
    mockMvc.perform(get(java.net.URI.create(location).getPath())).andExpect(status().isOk());
    mockMvc.perform(get("/api/tags/{id}", 999_999)).andExpect(status().isNotFound());
    mockMvc
        .perform(withJson(post("/api/tags"), asUser(teacher), "{\"name\":\"ab\\u0000cd\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_DATA"));
  }
}
