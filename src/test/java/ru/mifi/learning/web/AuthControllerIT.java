package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.AbstractIntegrationTest;

class AuthControllerIT extends AbstractIntegrationTest {

  @Test
  @DisplayName("регистрация создаёт студента: 201, Location, без passwordHash")
  void register_validRequest_returns201Student() throws Exception {
    // arrange
    String body = "{\"name\":\"Anna\",\"email\":\"Anna@Example.com\",\"password\":\"password123\"}";

    // act + assert
    mockMvc
        .perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/api/users/")))
        .andExpect(jsonPath("$.id").isNumber())
        .andExpect(jsonPath("$.email").value("anna@example.com"))
        .andExpect(jsonPath("$.role").value("STUDENT"))
        .andExpect(jsonPath("$.passwordHash").doesNotExist())
        .andExpect(jsonPath("$.password").doesNotExist());
    assertThat(userRepository.findByEmail("anna@example.com")).isPresent();
  }

  @Test
  @DisplayName("регистрация с занятым e-mail возвращает 409 EMAIL_TAKEN")
  void register_takenEmail_returns409() throws Exception {
    // arrange
    User existing = saveUser(Role.STUDENT);
    String body =
        "{\"name\":\"Other\",\"email\":\"%s\",\"password\":\"password123\"}"
            .formatted(existing.getEmail().toUpperCase());

    // act + assert
    mockMvc
        .perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.status").value(409))
        .andExpect(jsonPath("$.error").value("EMAIL_TAKEN"))
        .andExpect(jsonPath("$.path").value("/api/auth/register"));
  }

  @Test
  @DisplayName("регистрация с невалидным телом возвращает 400 и fieldErrors")
  void register_invalidBody_returns400WithFieldErrors() throws Exception {
    // arrange
    String body = "{\"name\":\"\",\"email\":\"not-an-email\",\"password\":\"short\"}";

    // act + assert
    mockMvc
        .perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("name")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("email")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("password")));
    assertThat(userRepository.count()).isZero();
  }

  @Test
  @DisplayName("вход с верным паролем возвращает токен Bearer")
  void login_validCredentials_returns200Token() throws Exception {
    // arrange
    User user = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(loginBody(user.getEmail(), PASSWORD)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty())
        .andExpect(jsonPath("$.tokenType").value("Bearer"))
        .andExpect(jsonPath("$.expiresIn").value(3600));
  }

  @Test
  @DisplayName("неверный пароль и неизвестный e-mail дают одинаковый 401 BAD_CREDENTIALS")
  void login_wrongPasswordOrUnknownEmail_returnsSame401() throws Exception {
    // arrange
    User user = saveUser(Role.STUDENT);

    // act
    MvcResult wrongPassword =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody(user.getEmail(), "wrong-password")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("BAD_CREDENTIALS"))
            .andReturn();
    MvcResult unknownEmail =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody("nobody@example.com", PASSWORD)))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.error").value("BAD_CREDENTIALS"))
            .andReturn();

    // assert
    String messageForPassword =
        JsonPath.read(wrongPassword.getResponse().getContentAsString(), "$.message");
    String messageForEmail =
        JsonPath.read(unknownEmail.getResponse().getContentAsString(), "$.message");
    assertThat(messageForPassword).isEqualTo(messageForEmail);
  }

  @Test
  @DisplayName("вход без пароля возвращает 400")
  void login_missingPassword_returns400() throws Exception {
    // arrange
    String body = "{\"email\":\"a@example.com\"}";

    // act + assert
    mockMvc
        .perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
  }

  @Test
  @DisplayName("сквозной сценарий: регистрация, вход, /api/users/me с выданным токеном")
  void registerLoginMe_realToken_returnsCurrentUser() throws Exception {
    // arrange
    String registerBody =
        "{\"name\":\"Boris\",\"email\":\"boris@example.com\",\"password\":\"password123\"}";
    mockMvc
        .perform(
            post("/api/auth/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(registerBody))
        .andExpect(status().isCreated());

    // act
    MvcResult login =
        mockMvc
            .perform(
                post("/api/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(loginBody("boris@example.com", "password123")))
            .andExpect(status().isOk())
            .andReturn();
    String token = JsonPath.read(login.getResponse().getContentAsString(), "$.accessToken");

    // assert
    mockMvc
        .perform(get("/api/users/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email").value("boris@example.com"))
        .andExpect(jsonPath("$.role").value("STUDENT"))
        .andExpect(
            content ->
                assertThat(content.getResponse().getContentAsString())
                    .doesNotContain("passwordHash"));
    mockMvc
        .perform(get("/api/users").header("Authorization", "Bearer " + token))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
  }

  private static String loginBody(String email, String password) {
    return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
  }

  @Test
  @DisplayName("регистрация с паролем длиннее 72 байт в UTF-8 возвращает 400, а не 500")
  void register_passwordOver72Bytes_returns400() throws Exception {
    String body =
        "{\"name\":\"Анна\",\"email\":\"long@example.com\",\"password\":\""
            + "я".repeat(40)
            + "\"}";
    mockMvc
        .perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[0].field").value("password"));
  }

  @Test
  @DisplayName("логин формой вместо JSON возвращает 415 UNSUPPORTED_MEDIA_TYPE, а не 500")
  void login_formBody_returns415() throws Exception {
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("email=a&password=b"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.error").value("UNSUPPORTED_MEDIA_TYPE"));
  }
}
