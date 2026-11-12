package ru.mifi.learning.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.exception.UnauthorizedException;

/**
 * Пользователь текущего запроса из токена. Вызывать только на защищённых эндпойнтах: на анониме
 * бросает 401, а не NPE.
 */
@Component
public class CurrentUser {

  public Long id() {
    return Long.valueOf(token().getToken().getSubject());
  }

  public Role role() {
    return token().getAuthorities().stream()
        .map(GrantedAuthority::getAuthority)
        .filter(authority -> authority.startsWith(JwtConfig.ROLE_PREFIX))
        .map(authority -> authority.substring(JwtConfig.ROLE_PREFIX.length()))
        .map(Role::valueOf)
        .findFirst()
        .orElseThrow(this::unauthorized);
  }

  public boolean isAdmin() {
    return role() == Role.ADMIN;
  }

  private JwtAuthenticationToken token() {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof JwtAuthenticationToken token && token.isAuthenticated()) {
      return token;
    }
    throw unauthorized();
  }

  private UnauthorizedException unauthorized() {
    return new UnauthorizedException("UNAUTHORIZED", "Требуется аутентификация");
  }
}
