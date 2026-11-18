package ru.mifi.learning.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
    validator.afterPropertiesSet();
    mockMvc =
        MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .setValidator(validator)
            .build();
  }

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @DisplayName("невалидное тело возвращает 400 VALIDATION_FAILED с fieldErrors")
  void invalidBody_returns400WithFieldErrors() throws Exception {
    // arrange
    String body = "{\"title\":\"\"}";

    // act + assert
    mockMvc
        .perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content(body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.status").value(400))
        .andExpect(jsonPath("$.path").value("/test/body"))
        .andExpect(jsonPath("$.fieldErrors[0].field").value("title"))
        .andExpect(jsonPath("$.fieldErrors[0].message").isNotEmpty());
  }

  @Test
  @DisplayName("AuthenticationException внутри контроллера возвращает 401 UNAUTHORIZED")
  void authenticationException_returns401() throws Exception {
    mockMvc
        .perform(get("/test/auth-failed"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("тело не в JSON возвращает 415 UNSUPPORTED_MEDIA_TYPE, а не 500")
  void nonJsonBody_returns415() throws Exception {
    // act + assert
    mockMvc
        .perform(post("/test/body").contentType(MediaType.TEXT_PLAIN).content("title=x"))
        .andExpect(status().isUnsupportedMediaType())
        .andExpect(jsonPath("$.error").value("UNSUPPORTED_MEDIA_TYPE"));
  }

  @Test
  @DisplayName("клиент не принимает JSON: 406 без тела, а не 500")
  void notAcceptable_returns406() throws Exception {
    // act + assert
    mockMvc
        .perform(get("/test/json").accept(MediaType.APPLICATION_XML))
        .andExpect(status().isNotAcceptable());
  }

  @Test
  @DisplayName("ошибка данных из БД (SQLSTATE класса 22) возвращает 400 INVALID_DATA, а не 409")
  void dataException_returns400() throws Exception {
    // act + assert
    mockMvc
        .perform(get("/test/data-error"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_DATA"));
  }

  @Test
  @DisplayName("битый JSON возвращает 400 MALFORMED_REQUEST")
  void malformedJson_returns400() throws Exception {
    mockMvc
        .perform(post("/test/body").contentType(MediaType.APPLICATION_JSON).content("{not json"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("MALFORMED_REQUEST"))
        .andExpect(jsonPath("$.fieldErrors").isEmpty());
  }

  @Test
  @DisplayName("неверный тип параметра возвращает 400 BAD_PARAMETER")
  void wrongParameterType_returns400() throws Exception {
    mockMvc
        .perform(get("/test/number").param("n", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_PARAMETER"));
  }

  @Test
  @DisplayName("отсутствующий обязательный параметр возвращает 400 BAD_PARAMETER")
  void missingParameter_returns400() throws Exception {
    mockMvc
        .perform(get("/test/number"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_PARAMETER"));
  }

  @Test
  @DisplayName("BusinessRuleException возвращает 400 с кодом из исключения")
  void businessRule_returns400WithCode() throws Exception {
    mockMvc
        .perform(get("/test/rule"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("SCORE_ABOVE_MAX"));
  }

  @Test
  @DisplayName("неверный пароль возвращает 401 BAD_CREDENTIALS")
  void badCredentials_returns401() throws Exception {
    mockMvc
        .perform(get("/test/credentials"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("BAD_CREDENTIALS"));
  }

  @Test
  @DisplayName("AccessDenied без аутентификации возвращает 401 UNAUTHORIZED")
  void accessDenied_anonymous_returns401() throws Exception {
    mockMvc
        .perform(get("/test/denied"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("AccessDenied для аутентифицированного возвращает 403 FORBIDDEN")
  void accessDenied_authenticated_returns403() throws Exception {
    // arrange
    SecurityContextHolder.getContext()
        .setAuthentication(new TestingAuthenticationToken("student", "n/a", "ROLE_STUDENT"));

    // act + assert
    mockMvc
        .perform(get("/test/denied"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
  }

  @Test
  @DisplayName("доменный запрет возвращает 403 с кодом из исключения")
  void forbiddenAction_returns403WithCode() throws Exception {
    mockMvc
        .perform(get("/test/forbidden-action"))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
  }

  @Test
  @DisplayName("NotFoundException возвращает 404 <ENTITY>_NOT_FOUND")
  void notFound_returns404() throws Exception {
    mockMvc
        .perform(get("/test/missing/42"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"))
        .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("42")));
  }

  @Test
  @DisplayName("неподдерживаемый метод возвращает 405 METHOD_NOT_ALLOWED")
  void unsupportedMethod_returns405() throws Exception {
    mockMvc
        .perform(delete("/test/number"))
        .andExpect(status().isMethodNotAllowed())
        .andExpect(jsonPath("$.error").value("METHOD_NOT_ALLOWED"));
  }

  @Test
  @DisplayName("ConflictException возвращает 409 с кодом из исключения")
  void conflict_returns409WithCode() throws Exception {
    mockMvc
        .perform(get("/test/conflict"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_ENROLLED"));
  }

  @Test
  @DisplayName("нарушение известного ограничения БД возвращает 409 с его кодом")
  void knownConstraintViolation_returns409WithMappedCode() throws Exception {
    mockMvc
        .perform(get("/test/constraint/uk_enrollment_student_course"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_ENROLLED"));
  }

  @Test
  @DisplayName("нарушение неизвестного ограничения возвращает 409 CONSTRAINT_VIOLATION")
  void unknownConstraintViolation_returns409Generic() throws Exception {
    mockMvc
        .perform(get("/test/constraint/some_other_key"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("CONSTRAINT_VIOLATION"));
  }

  @Test
  @DisplayName("конфликт версий возвращает 409 STALE_VERSION")
  void optimisticLock_returns409() throws Exception {
    mockMvc
        .perform(get("/test/stale"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("STALE_VERSION"));
  }

  @Test
  @DisplayName("неверная роль участника возвращает 422")
  void unprocessable_returns422() throws Exception {
    mockMvc
        .perform(get("/test/unprocessable"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error").value("NOT_A_TEACHER"));
  }

  @Test
  @DisplayName("непредвиденная ошибка возвращает 500 без деталей")
  void unexpected_returns500WithoutDetails() throws Exception {
    // act
    String json =
        mockMvc
            .perform(get("/test/boom"))
            .andExpect(status().isInternalServerError())
            .andExpect(jsonPath("$.error").value("INTERNAL_ERROR"))
            .andReturn()
            .getResponse()
            .getContentAsString();

    // assert
    assertThat(json)
        .doesNotContain(
            "secret detail",
            "IllegalStateException",
            "RuntimeException",
            "Exception",
            "java.",
            "at ru.");
  }

  record Payload(@NotBlank String title) {}

  @RestController
  static class ThrowingController {

    @PostMapping("/test/body")
    String body(@Valid @RequestBody Payload payload) {
      return payload.title();
    }

    @GetMapping("/test/number")
    String number(@RequestParam int n) {
      return String.valueOf(n);
    }

    @GetMapping("/test/rule")
    String rule() {
      throw new BusinessRuleException("SCORE_ABOVE_MAX", "Оценка выше максимальной");
    }

    @GetMapping("/test/credentials")
    String credentials() {
      throw new BadCredentialsException("bad");
    }

    @GetMapping("/test/denied")
    String denied() {
      throw new AccessDeniedException("denied");
    }

    @GetMapping("/test/forbidden-action")
    String forbiddenAction() {
      throw new ForbiddenActionException("NOT_ENROLLED", "Студент не записан");
    }

    @GetMapping("/test/missing/{id}")
    String missing(@PathVariable long id) {
      throw new NotFoundException("Course", id);
    }

    @GetMapping("/test/conflict")
    String conflict() {
      throw new ConflictException("ALREADY_ENROLLED", "Уже записан");
    }

    @GetMapping("/test/constraint/{name}")
    String constraint(@PathVariable String name) {
      SQLException sql = new SQLException("duplicate key");
      throw new DataIntegrityViolationException(
          "could not execute statement",
          new org.hibernate.exception.ConstraintViolationException(
              "duplicate", sql, "insert ...", name));
    }

    @GetMapping("/test/auth-failed")
    String authFailed() {
      throw new org.springframework.security.authentication.InsufficientAuthenticationException(
          "no token");
    }

    @GetMapping("/test/json")
    Payload json() {
      return new Payload("x");
    }

    @GetMapping("/test/data-error")
    String dataError() {
      SQLException sql = new SQLException("invalid byte sequence", "22021");
      throw new DataIntegrityViolationException("could not execute statement", sql);
    }

    @GetMapping("/test/stale")
    String stale() {
      throw new ObjectOptimisticLockingFailureException("Course", 1L);
    }

    @GetMapping("/test/unprocessable")
    String unprocessable() {
      throw new UnprocessableException("NOT_A_TEACHER", "Пользователь не преподаватель");
    }

    @GetMapping("/test/boom")
    String boom() {
      throw new IllegalStateException("secret detail");
    }
  }
}
