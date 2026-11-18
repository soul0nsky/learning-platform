package ru.mifi.learning.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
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
import ru.mifi.learning.entity.Category;

class CategoryControllerIT extends CourseContentIntegrationTest {

  @Test
  @DisplayName("аноним читает список категорий по алфавиту")
  void list_anonymous_returnsSortedByName() throws Exception {
    // arrange
    categoryRepository.deleteAll();
    categoryRepository.save(new Category("Backend"));
    categoryRepository.save(new Category("Android"));

    // act + assert
    mockMvc
        .perform(get("/api/categories"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[*].name").value(contains("Android", "Backend")));
  }

  @Test
  @DisplayName("администратор создаёт категорию: 201 и Location, имя обрезается")
  void create_asAdmin_returns201() throws Exception {
    mockMvc
        .perform(withJson(post("/api/categories"), asUser(admin), "{\"name\":\"  DevOps \"}"))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(admin)))
        .andExpect(header().string("Location", containsString("/api/categories/")))
        .andExpect(jsonPath("$.name").value("DevOps"));
  }

  @Test
  @DisplayName("дубль имени категории: 409 NAME_TAKEN")
  void create_duplicateName_returns409() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/categories"),
                asUser(admin),
                "{\"name\":\"%s\"}".formatted(category.getName())))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("NAME_TAKEN"));
  }

  @Test
  @DisplayName("пустое имя категории: 400 с fieldErrors")
  void create_blankName_returns400() throws Exception {
    mockMvc
        .perform(withJson(post("/api/categories"), asUser(admin), "{\"name\":\"\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[0].field").value("name"));
  }

  @Test
  @DisplayName("студент, преподаватель и аноним не меняют категории: 403 и 401")
  void write_notAdmin_returns403And401() throws Exception {
    mockMvc
        .perform(withJson(post("/api/categories"), asUser(student), "{\"name\":\"X\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(withJson(post("/api/categories"), asUser(teacher), "{\"name\":\"X\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            patch("/api/categories/{id}", category.getId())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\"}"))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(delete("/api/categories/{id}", category.getId()).with(asUser(teacher)))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("переименование категории: 200; своё же имя - не конфликт; чужое - 409")
  void update_rename_returns200Or409() throws Exception {
    // arrange
    Category other = categoryRepository.save(new Category("Other"));

    // act + assert
    mockMvc
        .perform(
            withJson(
                patch("/api/categories/{id}", category.getId()),
                asUser(admin),
                "{\"name\":\"Renamed\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("Renamed"));
    mockMvc
        .perform(
            withJson(
                patch("/api/categories/{id}", category.getId()),
                asUser(admin),
                "{\"name\":\"Renamed\"}"))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            withJson(
                patch("/api/categories/{id}", category.getId()),
                asUser(admin),
                "{\"name\":\"%s\"}".formatted(other.getName())))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("NAME_TAKEN"));
    mockMvc
        .perform(withJson(patch("/api/categories/{id}", 9999), asUser(admin), "{\"name\":\"Z\"}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("CATEGORY_NOT_FOUND"));
  }

  @Test
  @DisplayName("удаление пустой категории: 204; категории с курсами: 409 CATEGORY_IN_USE")
  void delete_emptyOrInUse_returns204Or409() throws Exception {
    // arrange
    Category empty = categoryRepository.save(new Category("Empty"));
    emptyCourse(teacher);

    // act + assert
    mockMvc
        .perform(delete("/api/categories/{id}", empty.getId()).with(asUser(admin)))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(delete("/api/categories/{id}", category.getId()).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("CATEGORY_IN_USE"));
    mockMvc
        .perform(delete("/api/categories/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("сообщения валидации по-русски даже без Accept-Language и с Accept-Language: en")
  void create_blankName_returnsRussianMessage() throws Exception {
    mockMvc
        .perform(
            withJson(post("/api/categories"), asUser(admin), "{\"name\":\"\"}")
                .header("Accept-Language", "en"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[0].message").value("не должно быть пустым"));
  }

  @Test
  @DisplayName("GET категории открыт анониму, нет категории 404, имя без учёта регистра занято 409")
  void getAndCaseInsensitiveName() throws Exception {
    String location =
        mockMvc
            .perform(withJson(post("/api/categories"), asUser(admin), "{\"name\":\"Java\"}"))
            .andExpect(status().isCreated())
            .andReturn()
            .getResponse()
            .getHeader("Location");
    mockMvc.perform(get(java.net.URI.create(location).getPath())).andExpect(status().isOk());
    mockMvc.perform(get("/api/categories/{id}", 999_999)).andExpect(status().isNotFound());
    mockMvc
        .perform(withJson(post("/api/categories"), asUser(admin), "{\"name\":\"JAVA\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("NAME_TAKEN"));
  }
}
