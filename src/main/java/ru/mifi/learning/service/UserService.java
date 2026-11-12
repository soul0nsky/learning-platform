package ru.mifi.learning.service;

import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.CreateUserRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.RegisterRequest;
import ru.mifi.learning.dto.UpdateUserRequest;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.Role;

public interface UserService {

  /** Создаёт пользователя-студента вместе с пустым профилем в одной транзакции. */
  UserResponse register(RegisterRequest request);

  /** Создание пользователя с любой ролью (только администратор). */
  UserResponse create(CreateUserRequest request);

  UserResponse getCurrent();

  UserResponse get(Long id);

  PageResponse<UserResponse> list(Role role, Pageable pageable);

  UserResponse update(Long id, UpdateUserRequest request);

  void delete(Long id);
}
