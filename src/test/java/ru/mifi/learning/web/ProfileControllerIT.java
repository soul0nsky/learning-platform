package ru.mifi.learning.web;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.AbstractIntegrationTest;

class ProfileControllerIT extends AbstractIntegrationTest {

  private static final String PROFILE_BODY =
      "{\"bio\":\"Java\",\"avatarUrl\":\"https://example.com/a.png\","
          + "\"contacts\":{\"phone\":\"+70000000000\",\"telegram\":\"@anna\",\"city\":\"Moscow\"}}";

  User admin;
  User student;

  @BeforeEach
  void setUp() {
    admin = saveUser(Role.ADMIN);
    student = saveUser(Role.STUDENT);
  }

  @Test
  @DisplayName("владелец читает свой пустой профиль: 200")
  void get_ownEmptyProfile_returns200() throws Exception {
    mockMvc
        .perform(get("/api/users/{id}/profile", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.userId").value(student.getId()))
        .andExpect(jsonPath("$.bio").doesNotExist())
        .andExpect(jsonPath("$.contacts").exists());
  }

  @Test
  @DisplayName("чужой профиль студенту недоступен: 403, администратору - 200")
  void get_foreignProfile_forbiddenForStudentAllowedForAdmin() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(get("/api/users/{id}/profile", other.getId()).with(asUser(student)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    mockMvc
        .perform(get("/api/users/{id}/profile", other.getId()).with(asUser(admin)))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("профиль без токена: 401; профиль несуществующего пользователя: 404")
  void get_withoutTokenOrUnknownUser_returns401And404() throws Exception {
    mockMvc
        .perform(get("/api/users/{id}/profile", student.getId()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(get("/api/users/{id}/profile", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("PROFILE_NOT_FOUND"));
  }

  @Test
  @DisplayName("PUT сохраняет профиль, GET возвращает сохранённые данные с контактами")
  void put_ownProfile_savesAndReturnsData() throws Exception {
    // act
    mockMvc
        .perform(
            put("/api/users/{id}/profile", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content(PROFILE_BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bio").value("Java"));

    // assert
    mockMvc
        .perform(get("/api/users/{id}/profile", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.avatarUrl").value("https://example.com/a.png"))
        .andExpect(jsonPath("$.contacts.phone").value("+70000000000"))
        .andExpect(jsonPath("$.contacts.telegram").value("@anna"))
        .andExpect(jsonPath("$.contacts.city").value("Moscow"));
  }

  @Test
  @DisplayName("повторный PUT заменяет профиль целиком")
  void put_twice_replacesProfileCompletely() throws Exception {
    // arrange
    mockMvc
        .perform(
            put("/api/users/{id}/profile", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content(PROFILE_BODY))
        .andExpect(status().isOk());

    // act + assert
    mockMvc
        .perform(
            put("/api/users/{id}/profile", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"bio\":\"Only bio\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.bio").value("Only bio"))
        .andExpect(jsonPath("$.avatarUrl").doesNotExist())
        .andExpect(jsonPath("$.contacts.city").doesNotExist());
  }

  @Test
  @DisplayName("PUT с невалидным URL и слишком длинным телефоном возвращает 400 с fieldErrors")
  void put_invalidFields_returns400() throws Exception {
    // arrange
    String body =
        "{\"avatarUrl\":\"not a url\",\"contacts\":{\"phone\":\"%s\"}}".formatted("9".repeat(40));

    // act + assert
    mockMvc
        .perform(
            put("/api/users/{id}/profile", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("avatarUrl")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("contacts.phone")));
  }

  @Test
  @DisplayName("PUT в чужой профиль студентом: 403")
  void put_foreignProfile_returns403() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(
            put("/api/users/{id}/profile", other.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content(PROFILE_BODY))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("PUT администратором для несуществующего пользователя: 404 USER_NOT_FOUND")
  void put_unknownUserAsAdmin_returns404() throws Exception {
    mockMvc
        .perform(
            put("/api/users/{id}/profile", 9999)
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(PROFILE_BODY))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
  }
}
