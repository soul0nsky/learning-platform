package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.net.URI;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.dto.ProgressResponse;
import ru.mifi.learning.service.ProgressService;

@Tag(name = "Прогресс и сертификаты")
@RestController
@RequiredArgsConstructor
public class ProgressController {

  private final ProgressService progressService;

  @Operation(summary = "Отметить урок пройденным (идемпотентно, студент-владелец записи)")
  @ApiResponse(responseCode = "200", description = "Текущий прогресс")
  @ApiResponse(responseCode = "400", description = "Урок не из курса этой записи")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужая запись (NOT_ENROLLED) или не студент")
  @ApiResponse(responseCode = "404", description = "Запись или урок не найдены")
  @PreAuthorize("hasRole('STUDENT')")
  @PutMapping("/api/enrollments/{id}/lessons/{lessonId}/completion")
  public ProgressResponse complete(@PathVariable Long id, @PathVariable Long lessonId) {
    return progressService.completeLesson(id, lessonId);
  }

  @Operation(summary = "Завершить курс и выдать сертификат (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "201", description = "Сертификат выдан, запись завершена")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не преподаватель этого курса")
  @ApiResponse(responseCode = "404", description = "Запись не найдена")
  @ApiResponse(responseCode = "409", description = "Не все уроки пройдены или уже завершено")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping("/api/enrollments/{id}/certificate")
  public ResponseEntity<CertificateResponse> issueCertificate(@PathVariable Long id) {
    CertificateResponse created = progressService.issueCertificate(id);
    URI location = URI.create("/api/enrollments/" + id + "/certificate");
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Сертификат записи (владелец записи, преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Сертификат найден")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужая запись")
  @ApiResponse(responseCode = "404", description = "Запись или сертификат не найдены")
  @GetMapping("/api/enrollments/{id}/certificate")
  public CertificateResponse certificate(@PathVariable Long id) {
    return progressService.certificateOf(id);
  }

  @Operation(summary = "Сертификаты студента (сам студент, администратор)")
  @ApiResponse(responseCode = "200", description = "Список сертификатов")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужие сертификаты")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @GetMapping("/api/users/{id}/certificates")
  public List<CertificateResponse> certificates(@PathVariable Long id) {
    return progressService.certificatesOf(id);
  }
}
