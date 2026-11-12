package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.LessonResponse;
import ru.mifi.learning.dto.LessonUpdateRequest;
import ru.mifi.learning.service.CourseContentService;

@Tag(name = "Уроки")
@RestController
@RequestMapping("/api/lessons")
@RequiredArgsConstructor
public class LessonController {

  private final CourseContentService contentService;

  @Operation(summary = "Урок по id (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Урок")
  @ApiResponse(responseCode = "404", description = "Урок не найден")
  @GetMapping("/{id}")
  public LessonResponse get(@PathVariable Long id) {
    return contentService.getLesson(id);
  }

  @Operation(summary = "Изменить урок (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Урок обновлён")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Урок не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PatchMapping("/{id}")
  public LessonResponse update(
      @PathVariable Long id, @Valid @RequestBody LessonUpdateRequest request) {
    return contentService.updateLesson(id, request);
  }

  @Operation(summary = "Удалить урок без данных студентов (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Урок удалён")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Урок не найден")
  @ApiResponse(responseCode = "409", description = "Есть данные студентов (HAS_LEARNING_DATA)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    contentService.deleteLesson(id);
    return ResponseEntity.noContent().build();
  }
}
