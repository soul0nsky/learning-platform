package ru.mifi.learning.security;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import ru.mifi.learning.dto.TokenResponse;
import ru.mifi.learning.entity.User;

/** Выпускает токен доступа. Refresh-токенов нет: по истечении срока нужен новый вход. */
@Service
@RequiredArgsConstructor
public class JwtService {

  private static final String TOKEN_TYPE = "Bearer";

  private final JwtEncoder encoder;
  private final JwtProperties properties;

  public TokenResponse issue(User user) {
    Instant now = Instant.now();
    JwtClaimsSet claims =
        JwtClaimsSet.builder()
            .subject(String.valueOf(user.getId()))
            .issuedAt(now)
            .expiresAt(now.plus(properties.ttl()))
            .claim("email", user.getEmail())
            .claim(JwtConfig.ROLES_CLAIM, List.of(user.getRole().name()))
            .build();
    // Без явного заголовка Nimbus выберет RS256 и не найдёт ключ для подписи.
    JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
    String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    return new TokenResponse(token, TOKEN_TYPE, properties.ttl().toSeconds());
  }
}
