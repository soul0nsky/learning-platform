package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.NotificationReadRequest;
import ru.mifi.learning.dto.NotificationResponse;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.service.NotificationService;

@Tag(name = "Уведомления")
@Validated
@RestController
@RequiredArgsConstructor
public class NotificationController {

  private static final Set<String> SORT_FIELDS = Set.of("id");

  private final NotificationService notificationService;

  @Operation(summary = "Мои уведомления, новые сверху; unread=true: только непрочитанные")
  @ApiResponse(responseCode = "200", description = "Страница уведомлений")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @GetMapping("/api/users/me/notifications")
  public PageResponse<NotificationResponse> myNotifications(
      @RequestParam(defaultValue = "false") boolean unread,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return notificationService.myNotifications(
        unread, PageRequests.of(page, size, "id,desc", SORT_FIELDS));
  }

  @Operation(summary = "Пометить своё уведомление прочитанным (повтор безопасен)")
  @ApiResponse(responseCode = "200", description = "Уведомление прочитано")
  @ApiResponse(responseCode = "400", description = "В теле не read=true")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "404", description = "Уведомление не найдено или чужое")
  @PatchMapping("/api/notifications/{id}")
  public NotificationResponse markRead(
      @PathVariable Long id, @Valid @RequestBody NotificationReadRequest request) {
    return notificationService.markRead(id);
  }
}
