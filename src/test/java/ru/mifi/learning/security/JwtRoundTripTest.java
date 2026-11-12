package ru.mifi.learning.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mifi.learning.dto.TokenResponse;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;

/** Проверяет связку «выпустить токен, проверить подпись, получить роль» без контекста Spring. */
class JwtRoundTripTest {

  private static final String SECRET =
      Base64.getEncoder().encodeToString("unit-test-secret-key-32-bytes-long!".getBytes());

  private final JwtConfig config = new JwtConfig();
  private SecretKey key;
  private JwtEncoder encoder;
  private JwtDecoder decoder;
  private JwtAuthenticationConverter converter;

  @BeforeEach
  void setUp() {
    key = config.jwtSecretKey(new JwtProperties(SECRET, Duration.ofHours(1)));
    encoder = config.jwtEncoder(key);
    decoder = config.jwtDecoder(key);
    converter = config.jwtAuthenticationConverter();
  }

  @Test
  @DisplayName("токен HS256 проходит выпуск, проверку и даёт ROLE_STUDENT")
  void encodeDecode_studentToken_givesRoleStudentAuthority() {
    // arrange
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject("7")
            .issuedAt(now)
            .expiresAt(now.plusSeconds(60))
            .claim("roles", List.of("STUDENT"))
            .build();
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();

    // act
    String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    Jwt decoded = decoder.decode(token);
    JwtAuthenticationToken authentication = (JwtAuthenticationToken) converter.convert(decoded);

    // assert
    assertThat(authentication.getName()).isEqualTo("7");
    assertThat(authentication.getAuthorities())
        .extracting(GrantedAuthority::getAuthority)
        .containsExactly("ROLE_STUDENT");
  }

  @Test
  @DisplayName("токен, подписанный чужим ключом, отклоняется")
  void decode_tokenSignedWithOtherKey_isRejected() {
    // arrange
    SecretKey otherKey =
        new SecretKeySpec("another-secret-key-32-bytes-long!!".getBytes(), "HmacSHA256");
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder().subject("7").issuedAt(now).expiresAt(now.plusSeconds(60)).build();
    String forged =
        new NimbusJwtEncoder(new ImmutableSecret<>(otherKey))
            .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
            .getTokenValue();

    // act + assert
    assertThatThrownBy(() -> decoder.decode(forged)).isInstanceOf(JwtException.class);
  }

  @Test
  @DisplayName("JwtService выпускает токен с sub, email, roles и сроком из настроек")
  void issue_user_containsSubjectEmailRolesAndExpiry() {
    // arrange
    User user = new User("Anna", "anna@example.com", "hash", Role.TEACHER);
    ReflectionTestUtils.setField(user, "id", 42L);
    JwtService service = new JwtService(encoder, new JwtProperties(SECRET, Duration.ofMinutes(30)));

    // act
    TokenResponse response = service.issue(user);
    Jwt decoded = decoder.decode(response.accessToken());

    // assert
    assertThat(response.tokenType()).isEqualTo("Bearer");
    assertThat(response.expiresIn()).isEqualTo(1800);
    assertThat(decoded.getSubject()).isEqualTo("42");
    assertThat(decoded.<String>getClaim("email")).isEqualTo("anna@example.com");
    assertThat(decoded.<List<String>>getClaim("roles")).containsExactly("TEACHER");
    assertThat(Duration.between(decoded.getIssuedAt(), decoded.getExpiresAt()))
        .isEqualTo(Duration.ofMinutes(30));
  }

  @Test
  @DisplayName("слишком короткий ключ отклоняется понятным сообщением")
  void jwtSecretKey_tooShortSecret_failsWithMessage() {
    // arrange
    String shortSecret = Base64.getEncoder().encodeToString("short".getBytes());

    // act + assert
    assertThatThrownBy(
            () -> config.jwtSecretKey(new JwtProperties(shortSecret, Duration.ofHours(1))))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("app.jwt.secret");
  }
}
