package ru.mifi.learning.service.impl;

import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.LoginRequest;
import ru.mifi.learning.dto.RegisterRequest;
import ru.mifi.learning.dto.TokenResponse;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.UnauthorizedException;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.JwtService;
import ru.mifi.learning.service.AuthService;
import ru.mifi.learning.service.UserService;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

  private final UserService userService;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final JwtService jwtService;

  @Override
  public UserResponse register(RegisterRequest request) {
    return userService.register(request);
  }

  @Override
  @Transactional(readOnly = true)
  public TokenResponse login(LoginRequest request) {
    String email = request.email().trim().toLowerCase(Locale.ROOT);
    // Одинаковый ответ для «нет такого e-mail» и «неверный пароль»: не раскрываем, кто
    // зарегистрирован.
    User user =
        userRepository
            .findByEmail(email)
            .filter(found -> passwordEncoder.matches(request.password(), found.getPasswordHash()))
            .orElseThrow(
                () -> new UnauthorizedException("BAD_CREDENTIALS", "Неверный e-mail или пароль"));
    return jwtService.issue(user);
  }
}
