package ru.mifi.learning.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.AbstractIntegrationTest;

class UserControllerIT extends AbstractIntegrationTest {

  User admin;
  User student;

  @BeforeEach
  void setUp() {
    admin = saveUser(Role.ADMIN);
    student = saveUser(Role.STUDENT);
  }

  @Test
  @DisplayName("GET /me возвращает данные текущего пользователя")
  void me_authenticated_returnsCurrentUser() throws Exception {
    mockMvc
        .perform(get("/api/users/me").with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(student.getId()))
        .andExpect(jsonPath("$.email").value(student.getEmail()))
        .andExpect(jsonPath("$.role").value("STUDENT"))
        .andExpect(content().string(not(containsString("passwordHash"))));
  }

  @Test
  @DisplayName("GET /me без токена возвращает 401")
  void me_withoutToken_returns401() throws Exception {
    mockMvc.perform(get("/api/users/me")).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("администратор получает страницу пользователей с фильтром по роли")
  void list_asAdmin_returnsFilteredPage() throws Exception {
    mockMvc
        .perform(get("/api/users").param("role", "STUDENT").param("size", "10").with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].id").value(student.getId()))
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.page").value(0))
        .andExpect(content().string(not(containsString("passwordHash"))));
  }

  @Test
  @DisplayName("список пользователей без фильтра содержит всех")
  void list_noRoleFilter_returnsAllUsers() throws Exception {
    mockMvc
        .perform(get("/api/users").with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2));
  }

  @Test
  @DisplayName("размер страницы вне 1..100 возвращает 400")
  void list_sizeOutOfRange_returns400() throws Exception {
    mockMvc
        .perform(get("/api/users").param("size", "500").with(asUser(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
  }

  @Test
  @DisplayName("неизвестная роль в фильтре возвращает 400 BAD_PARAMETER")
  void list_unknownRole_returns400() throws Exception {
    mockMvc
        .perform(get("/api/users").param("role", "WIZARD").with(asUser(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_PARAMETER"));
  }

  @Test
  @DisplayName("студент не видит список пользователей: 403")
  void list_asStudent_returns403() throws Exception {
    mockMvc
        .perform(get("/api/users").with(asUser(student)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
  }

  @Test
  @DisplayName("администратор создаёт преподавателя: 201 и Location")
  void create_teacherAsAdmin_returns201() throws Exception {
    // arrange
    String body =
        "{\"name\":\"Tom\",\"email\":\"tom@example.com\",\"password\":\"password123\",\"role\":\"TEACHER\"}";

    // act + assert
    mockMvc
        .perform(
            post("/api/users")
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/api/users/")))
        .andExpect(jsonPath("$.role").value("TEACHER"))
        .andExpect(jsonPath("$.passwordHash").doesNotExist());
  }

  @Test
  @DisplayName("студент не может создавать пользователей: 403")
  void create_asStudent_returns403() throws Exception {
    // arrange
    String body =
        "{\"name\":\"Tom\",\"email\":\"tom@example.com\",\"password\":\"password123\",\"role\":\"ADMIN\"}";

    // act + assert
    mockMvc
        .perform(
            post("/api/users")
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("создание без роли возвращает 400, с занятым e-mail - 409")
  void create_missingRoleOrTakenEmail_returns400And409() throws Exception {
    // arrange
    String noRole = "{\"name\":\"Tom\",\"email\":\"tom@example.com\",\"password\":\"password123\"}";
    String taken =
        "{\"name\":\"Tom\",\"email\":\"%s\",\"password\":\"password123\",\"role\":\"TEACHER\"}"
            .formatted(student.getEmail());

    // act + assert
    mockMvc
        .perform(
            post("/api/users")
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(noRole))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("role")));
    mockMvc
        .perform(
            post("/api/users")
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(taken))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));
  }

  @Test
  @DisplayName("студент читает себя, администратор читает любого")
  void get_ownOrAsAdmin_returns200() throws Exception {
    mockMvc
        .perform(get("/api/users/{id}", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(student.getId()));
    mockMvc
        .perform(get("/api/users/{id}", student.getId()).with(asUser(admin)))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("студент не читает чужого пользователя: 403")
  void get_otherUserAsStudent_returns403() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(get("/api/users/{id}", other.getId()).with(asUser(student)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
  }

  @Test
  @DisplayName("несуществующий пользователь для администратора: 404 USER_NOT_FOUND")
  void get_unknownIdAsAdmin_returns404() throws Exception {
    mockMvc
        .perform(get("/api/users/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
  }

  @Test
  @DisplayName("студент меняет своё имя и e-mail (в нижнем регистре)")
  void update_ownNameAndEmail_returns200() throws Exception {
    // arrange
    String body = "{\"name\":\"New Name\",\"email\":\"New.Mail@Example.com\"}";

    // act + assert
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name").value("New Name"))
        .andExpect(jsonPath("$.email").value("new.mail@example.com"))
        .andExpect(jsonPath("$.role").value("STUDENT"));
  }

  @Test
  @DisplayName("студент не может повысить себе роль: 403")
  void update_ownRoleAsStudent_returns403() throws Exception {
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"ADMIN\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("администратор меняет роль пользователя")
  void update_roleAsAdmin_returns200() throws Exception {
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"TEACHER\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.role").value("TEACHER"));
  }

  @Test
  @DisplayName("смена e-mail на занятый возвращает 409 EMAIL_TAKEN")
  void update_takenEmail_returns409() throws Exception {
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\"}".formatted(admin.getEmail())))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"));
  }

  @Test
  @DisplayName("PATCH с невалидными полями возвращает 400, с чужим id - 403")
  void update_invalidBodyOrForeignUser_returns400And403() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"bad\",\"password\":\"123\",\"name\":\"  \"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors", hasSize(3)));
    mockMvc
        .perform(
            patch("/api/users/{id}", other.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"Hacked\"}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("PATCH несуществующего пользователя администратором возвращает 404")
  void update_unknownIdAsAdmin_returns404() throws Exception {
    mockMvc
        .perform(
            patch("/api/users/{id}", 9999)
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"X\"}"))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("администратор удаляет пользователя без данных: 204")
  void delete_userWithoutData_returns204() throws Exception {
    mockMvc
        .perform(delete("/api/users/{id}", student.getId()).with(asUser(admin)))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(get("/api/users/{id}", student.getId()).with(asUser(admin)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("удаление преподавателя с курсом возвращает 409 USER_HAS_DATA")
  void delete_teacherWithCourse_returns409() throws Exception {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    saveCourse(teacher);

    // act + assert
    mockMvc
        .perform(delete("/api/users/{id}", teacher.getId()).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("USER_HAS_DATA"));
  }

  @Test
  @DisplayName("удаление: несуществующий id - 404, студент - 403")
  void delete_unknownIdOrAsStudent_returns404And403() throws Exception {
    mockMvc
        .perform(delete("/api/users/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(delete("/api/users/{id}", admin.getId()).with(asUser(student)))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("пустой или пробельный e-mail в PATCH возвращает 400, а не 500")
  void update_blankEmail_returns400() throws Exception {
    for (String email : new String[] {"", "   "}) {
      mockMvc
          .perform(
              patch("/api/users/{id}", student.getId())
                  .with(asUser(student))
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"email\":\"" + email + "\"}"))
          .andExpect(status().isBadRequest())
          .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    }
  }

  @Test
  @DisplayName("пароль длиннее 72 байт в UTF-8 возвращает 400, 36 кириллических символов проходят")
  void update_passwordOver72Bytes_returns400() throws Exception {
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + "я".repeat(40) + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"password\":\"" + "я".repeat(36) + "\"}"))
        .andExpect(status().isOk());
  }

  @Test
  @DisplayName("роль преподавателя с курсами и студента с записью сменить нельзя: 409 ROLE_IN_USE")
  void update_roleInUse_returns409() throws Exception {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    var course = saveCourse(teacher);
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
        .andExpect(status().isCreated());

    // act + assert
    mockMvc
        .perform(
            patch("/api/users/{id}", teacher.getId())
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"STUDENT\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ROLE_IN_USE"));
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"TEACHER\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ROLE_IN_USE"));
  }

  @Test
  @DisplayName("студента с отзывом о курсе нельзя сделать преподавателем, даже после отписки: 409")
  void update_studentWithReviewOnly_returns409() throws Exception {
    // arrange: запись, отзыв, отписка; остаётся только отзыв
    var course = saveCourse(saveUser(Role.TEACHER));
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
        .andExpect(status().isCreated());
    mockMvc
        .perform(
            post("/api/courses/{id}/reviews", course.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rating\":5,\"comment\":\"ok\"}"))
        .andExpect(status().isCreated());
    mockMvc
        .perform(
            delete("/api/courses/{c}/enrollments/{s}", course.getId(), student.getId())
                .with(asUser(student)))
        .andExpect(status().isNoContent());

    // act + assert
    mockMvc
        .perform(
            patch("/api/users/{id}", student.getId())
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"role\":\"TEACHER\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ROLE_IN_USE"));
  }

  @Test
  @DisplayName("администратор создаёт пользователя с паролем длиннее 72 байт: 400")
  void create_passwordOver72Bytes_returns400() throws Exception {
    mockMvc
        .perform(
            post("/api/users")
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    "{\"name\":\"Tom\",\"email\":\"tom72@example.com\",\"password\":\""
                        + "я".repeat(40)
                        + "\",\"role\":\"TEACHER\"}"))
        .andExpect(status().isBadRequest());
  }
}
