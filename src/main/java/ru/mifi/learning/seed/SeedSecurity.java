package ru.mifi.learning.seed;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.Supplier;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;

/**
 * Выполняет действие от имени пользователя без HTTP-запроса. Сервисы читают id и роль из {@code
 * Jwt} в контексте безопасности; при старте приложения он пуст, поэтому сидер кладёт туда
 * синтетический токен с теми же {@code sub} и {@code roles}, что у токена из {@code JwtService}.
 */
@Component
public class SeedSecurity {

  private static final String ROLES_CLAIM = "roles";
  private static final String ROLE_PREFIX = "ROLE_";
  private static final Duration TOKEN_TTL = Duration.ofMinutes(5);

  public <T> T runAs(UserResponse user, Supplier<T> action) {
    return runAs(user.id(), user.role(), action);
  }

  public void runAs(UserResponse user, Runnable action) {
    runAs(user.id(), user.role(), action);
  }

  public <T> T runAs(User user, Supplier<T> action) {
    return runAs(user.getId(), user.getRole(), action);
  }

  public void runAs(User user, Runnable action) {
    runAs(user.getId(), user.getRole(), action);
  }

  private void runAs(Long id, Role role, Runnable action) {
    runAs(
        id,
        role,
        () -> {
          action.run();
          return null;
        });
  }

  private <T> T runAs(Long id, Role role, Supplier<T> action) {
    SecurityContext previous = SecurityContextHolder.getContext();
    SecurityContext context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(
        new JwtAuthenticationToken(
            tokenOf(id, role), List.of(new SimpleGrantedAuthority(ROLE_PREFIX + role.name()))));
    SecurityContextHolder.setContext(context);
    try {
      return action.get();
    } finally {
      if (previous.getAuthentication() == null) {
        SecurityContextHolder.clearContext();
      } else {
        SecurityContextHolder.setContext(previous);
      }
    }
  }

  private Jwt tokenOf(Long id, Role role) {
    Instant now = Instant.now();
    return Jwt.withTokenValue("seed")
        .header("alg", "none")
        .subject(String.valueOf(id))
        .claim(ROLES_CLAIM, List.of(role.name()))
        .issuedAt(now)
        .expiresAt(now.plus(TOKEN_TTL))
        .build();
  }
}
