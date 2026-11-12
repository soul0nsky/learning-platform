package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Instant;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.security.JwtService;
import ru.mifi.learning.support.AbstractIntegrationTest;

class SecurityErrorsIT extends AbstractIntegrationTest {

  @Autowired JwtService jwtService;
  @Autowired JwtEncoder jwtEncoder;

  @Test
  @DisplayName("запрос к защищённому пути без токена возвращает 401 в формате ErrorDto")
  void noToken_returns401ErrorDto() throws Exception {
    mockMvc
        .perform(get("/api/users/me"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.status").value(401))
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"))
        .andExpect(jsonPath("$.path").value("/api/users/me"))
        .andExpect(jsonPath("$.timestamp").isNotEmpty())
        .andExpect(jsonPath("$.fieldErrors").isEmpty());
  }

  @Test
  @DisplayName("студент на эндпойнте администратора получает 403 в формате ErrorDto")
  void wrongRole_returns403ErrorDto() throws Exception {
    // arrange
    User student = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(get("/api/users").with(asUser(student)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.status").value(403))
        .andExpect(jsonPath("$.error").value("FORBIDDEN"))
        .andExpect(jsonPath("$.path").value("/api/users"));
  }

  @Test
  @DisplayName("просроченный токен (exp больше чем на 60 с в прошлом) возвращает 401")
  void expiredToken_returns401() throws Exception {
    // arrange
    User student = saveUser(Role.STUDENT);
    Instant issued = Instant.now().minusSeconds(600);
    String expired = encode(jwtEncoder, student, issued, issued.plusSeconds(300));

    // act + assert
    mockMvc
        .perform(get("/api/users/me").header("Authorization", "Bearer " + expired))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("токен с подписью чужого ключа возвращает 401")
  void tokenWithForeignSignature_returns401() throws Exception {
    // arrange
    User student = saveUser(Role.STUDENT);
    SecretKey foreignKey =
        new SecretKeySpec("foreign-secret-key-32-bytes-long!".getBytes(), "HmacSHA256");
    Instant now = Instant.now();
    String forged =
        encode(
            new NimbusJwtEncoder(new ImmutableSecret<>(foreignKey)),
            student,
            now,
            now.plusSeconds(300));

    // act + assert
    mockMvc
        .perform(get("/api/users/me").header("Authorization", "Bearer " + forged))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("мусор вместо токена возвращает 401")
  void malformedToken_returns401() throws Exception {
    mockMvc
        .perform(get("/api/users/me").header("Authorization", "Bearer not-a-jwt"))
        .andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.error").value("UNAUTHORIZED"));
  }

  @Test
  @DisplayName("действующий токен проходит проверку и открывает защищённый путь")
  void validToken_passesAuthentication() throws Exception {
    // arrange
    User student = saveUser(Role.STUDENT);
    String token = jwtService.issue(student).accessToken();

    // act + assert
    mockMvc
        .perform(get("/api/users/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(student.getId()));
  }

  @Test
  @DisplayName("публичные пути доступны без токена")
  void publicPaths_withoutToken_areNotRejected() throws Exception {
    for (String path :
        List.of("/v3/api-docs", "/actuator/health", "/api/courses", "/api/categories")) {
      int status = mockMvc.perform(get(path)).andReturn().getResponse().getStatus();
      assertThat(status).as(path).isNotIn(401, 403);
    }
  }

  @Test
  @DisplayName("путь студентов курса закрыт, хотя GET /api/courses/{id} открыт")
  void courseStudents_withoutToken_returns401() throws Exception {
    mockMvc.perform(get("/api/courses/1/students")).andExpect(status().isUnauthorized());
  }

  private static String encode(JwtEncoder encoder, User user, Instant issuedAt, Instant expiresAt) {
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(String.valueOf(user.getId()))
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .claim("roles", List.of(user.getRole().name()))
            .build();
    return encoder
        .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
        .getTokenValue();
  }
}
