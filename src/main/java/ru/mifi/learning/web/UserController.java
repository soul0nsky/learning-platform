package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.CreateUserRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.UpdateUserRequest;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.service.UserService;

@Tag(name = "Пользователи")
@Validated
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

  private final UserService userService;

  @Operation(summary = "Текущий пользователь")
  @ApiResponse(responseCode = "200", description = "Данные пользователя из токена")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @GetMapping("/me")
  public UserResponse me() {
    return userService.getCurrent();
  }

  @Operation(summary = "Список пользователей (администратор)")
  @ApiResponse(responseCode = "200", description = "Страница пользователей")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы или роли")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль ADMIN")
  @PreAuthorize("hasRole('ADMIN')")
  @GetMapping
  public PageResponse<UserResponse> list(
      @RequestParam(required = false) Role role,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return userService.list(role, PageRequest.of(page, size, Sort.by("id")));
  }

  @Operation(summary = "Создать пользователя с любой ролью (администратор)")
  @ApiResponse(responseCode = "201", description = "Пользователь создан")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль ADMIN")
  @ApiResponse(responseCode = "409", description = "E-mail занят (EMAIL_TAKEN)")
  @PreAuthorize("hasRole('ADMIN')")
  @PostMapping
  public ResponseEntity<UserResponse> create(@Valid @RequestBody CreateUserRequest request) {
    UserResponse created = userService.create(request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Пользователь по id (администратор или сам пользователь)")
  @ApiResponse(responseCode = "200", description = "Данные пользователя")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой пользователь")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @GetMapping("/{id}")
  public UserResponse get(@PathVariable Long id) {
    return userService.get(id);
  }

  @Operation(summary = "Изменить пользователя; роль меняет только администратор")
  @ApiResponse(responseCode = "200", description = "Пользователь обновлён")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой пользователь или смена роли без прав")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @ApiResponse(responseCode = "409", description = "E-mail занят (EMAIL_TAKEN)")
  @PatchMapping("/{id}")
  public UserResponse update(@PathVariable Long id, @Valid @RequestBody UpdateUserRequest request) {
    return userService.update(id, request);
  }

  @Operation(summary = "Удалить пользователя (администратор)")
  @ApiResponse(responseCode = "204", description = "Пользователь удалён")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль ADMIN")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @ApiResponse(responseCode = "409", description = "Есть связанные данные (USER_HAS_DATA)")
  @PreAuthorize("hasRole('ADMIN')")
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    userService.delete(id);
    return ResponseEntity.noContent().build();
  }
}
