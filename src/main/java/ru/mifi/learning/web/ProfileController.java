package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.ProfileRequest;
import ru.mifi.learning.dto.ProfileResponse;
import ru.mifi.learning.service.ProfileService;

@Tag(name = "Профили")
@RestController
@RequestMapping("/api/users/{id}/profile")
@RequiredArgsConstructor
public class ProfileController {

  private final ProfileService profileService;

  @Operation(summary = "Профиль пользователя (администратор или владелец)")
  @ApiResponse(responseCode = "200", description = "Профиль")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой профиль")
  @ApiResponse(responseCode = "404", description = "Профиль не найден")
  @GetMapping
  public ProfileResponse get(@PathVariable Long id) {
    return profileService.get(id);
  }

  @Operation(summary = "Заменить профиль целиком (администратор или владелец)")
  @ApiResponse(responseCode = "200", description = "Профиль сохранён")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой профиль")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @PutMapping
  public ProfileResponse put(@PathVariable Long id, @Valid @RequestBody ProfileRequest request) {
    return profileService.put(id, request);
  }
}
