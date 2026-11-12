package ru.mifi.learning.service;

import ru.mifi.learning.dto.LoginRequest;
import ru.mifi.learning.dto.RegisterRequest;
import ru.mifi.learning.dto.TokenResponse;
import ru.mifi.learning.dto.UserResponse;

public interface AuthService {

  /** Самостоятельная регистрация: всегда роль STUDENT. */
  UserResponse register(RegisterRequest request);

  TokenResponse login(LoginRequest request);
}
