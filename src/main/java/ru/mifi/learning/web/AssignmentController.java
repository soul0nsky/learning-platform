package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.AssignmentRequest;
import ru.mifi.learning.dto.AssignmentResponse;
import ru.mifi.learning.dto.AssignmentUpdateRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.SubmissionRequest;
import ru.mifi.learning.dto.SubmissionResponse;
import ru.mifi.learning.entity.SubmissionStatus;
import ru.mifi.learning.service.AssignmentService;
import ru.mifi.learning.service.SubmissionService;

@Tag(name = "Задания")
@Validated
@RestController
@RequiredArgsConstructor
public class AssignmentController {

  private static final Set<String> SORT_FIELDS = Set.of("id", "submittedAt", "score");

  private final AssignmentService assignmentService;
  private final SubmissionService submissionService;

  @Operation(summary = "Добавить задание к уроку (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "201", description = "Задание создано")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Урок не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping("/api/lessons/{lessonId}/assignments")
  public ResponseEntity<AssignmentResponse> create(
      @PathVariable Long lessonId, @Valid @RequestBody AssignmentRequest request) {
    AssignmentResponse created = assignmentService.create(lessonId, request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/assignments/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Задание (записанный студент, преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Задание")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не записан на курс или чужой курс")
  @ApiResponse(responseCode = "404", description = "Задание не найдено")
  @GetMapping("/api/assignments/{id}")
  public AssignmentResponse get(@PathVariable Long id) {
    return assignmentService.get(id);
  }

  @Operation(summary = "Задания урока (записанный студент, преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Список заданий")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не записан на курс или чужой курс")
  @ApiResponse(responseCode = "404", description = "Урок не найден")
  @GetMapping("/api/lessons/{lessonId}/assignments")
  public List<AssignmentResponse> listByLesson(@PathVariable Long lessonId) {
    return assignmentService.listByLesson(lessonId);
  }

  @Operation(summary = "Изменить задание (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Задание обновлено")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Задание не найдено")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PatchMapping("/api/assignments/{id}")
  public AssignmentResponse update(
      @PathVariable Long id, @Valid @RequestBody AssignmentUpdateRequest request) {
    return assignmentService.update(id, request);
  }

  @Operation(summary = "Удалить задание без решений (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Задание удалено")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Задание не найдено")
  @ApiResponse(responseCode = "409", description = "Есть решения (HAS_LEARNING_DATA)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/api/assignments/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    assignmentService.delete(id);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "Отправить решение задания (записанный студент)")
  @ApiResponse(responseCode = "201", description = "Решение принято, late вычислен")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не студент или не записан (NOT_ENROLLED)")
  @ApiResponse(responseCode = "404", description = "Задание не найдено")
  @ApiResponse(responseCode = "409", description = "Решение уже отправлено (ALREADY_SUBMITTED)")
  @PreAuthorize("hasRole('STUDENT')")
  @PostMapping("/api/assignments/{id}/submissions")
  public ResponseEntity<SubmissionResponse> submit(
      @PathVariable Long id, @Valid @RequestBody SubmissionRequest request) {
    SubmissionResponse created = submissionService.submit(id, request.content());
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/assignments/{id}/submissions")
            .buildAndExpand(id)
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Решения задания (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Страница решений")
  @ApiResponse(
      responseCode = "400",
      description = "Неверные параметры страницы, статуса или сортировки")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс или студент")
  @ApiResponse(responseCode = "404", description = "Задание не найдено")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @GetMapping("/api/assignments/{id}/submissions")
  public PageResponse<SubmissionResponse> submissions(
      @PathVariable Long id,
      @RequestParam(required = false) SubmissionStatus status,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(defaultValue = "id,asc") String sort) {
    return submissionService.submissionsOf(
        id, status, PageRequests.of(page, size, sort, SORT_FIELDS));
  }
}
