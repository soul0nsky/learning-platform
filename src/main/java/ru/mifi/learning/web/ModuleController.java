package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.LessonRequest;
import ru.mifi.learning.dto.LessonResponse;
import ru.mifi.learning.dto.ModuleRequest;
import ru.mifi.learning.dto.ModuleResponse;
import ru.mifi.learning.dto.ModuleUpdateRequest;
import ru.mifi.learning.service.CourseContentService;

@Tag(name = "Модули")
@RestController
@RequiredArgsConstructor
public class ModuleController {

  private final CourseContentService contentService;

  @Operation(summary = "Добавить модуль в курс (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "201", description = "Модуль создан")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping("/api/courses/{courseId}/modules")
  public ResponseEntity<ModuleResponse> addModule(
      @PathVariable Long courseId, @Valid @RequestBody ModuleRequest request) {
    ModuleResponse created = contentService.addModule(courseId, request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/modules/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Модуль по id (открыт всем, как структура курса)")
  @ApiResponse(responseCode = "200", description = "Модуль найден")
  @ApiResponse(responseCode = "404", description = "Модуль не найден")
  @GetMapping("/api/modules/{id}")
  public ModuleResponse getModule(@PathVariable Long id) {
    return contentService.getModule(id);
  }

  @Operation(summary = "Изменить модуль (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Модуль обновлён")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Модуль не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PatchMapping("/api/modules/{id}")
  public ModuleResponse updateModule(
      @PathVariable Long id, @Valid @RequestBody ModuleUpdateRequest request) {
    return contentService.updateModule(id, request);
  }

  @Operation(summary = "Удалить модуль без данных студентов (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Модуль удалён с уроками и тестом")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Модуль не найден")
  @ApiResponse(responseCode = "409", description = "Есть данные студентов (HAS_LEARNING_DATA)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/api/modules/{id}")
  public ResponseEntity<Void> deleteModule(@PathVariable Long id) {
    contentService.deleteModule(id);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "Добавить урок в модуль (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "201", description = "Урок создан")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Модуль не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping("/api/modules/{moduleId}/lessons")
  public ResponseEntity<LessonResponse> addLesson(
      @PathVariable Long moduleId, @Valid @RequestBody LessonRequest request) {
    LessonResponse created = contentService.addLesson(moduleId, request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/lessons/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }
}
