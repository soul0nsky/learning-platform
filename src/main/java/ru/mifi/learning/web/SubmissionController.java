package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.GradeRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.SubmissionResponse;
import ru.mifi.learning.service.SubmissionService;

@Tag(name = "Решения")
@Validated
@RestController
@RequiredArgsConstructor
public class SubmissionController {

  private static final Set<String> SORT_FIELDS = Set.of("id", "submittedAt", "score");

  private final SubmissionService submissionService;

  @Operation(summary = "Решение по id (автор, преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Решение найдено")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужое решение")
  @ApiResponse(responseCode = "404", description = "Решение не найдено")
  @GetMapping("/api/submissions/{id}")
  public SubmissionResponse get(@PathVariable Long id) {
    return submissionService.get(id);
  }

  @Operation(summary = "Оценить решение (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Решение оценено, статус GRADED")
  @ApiResponse(responseCode = "400", description = "Оценка вне диапазона (SCORE_OUT_OF_RANGE)")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс или студент")
  @ApiResponse(responseCode = "404", description = "Решение не найдено")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PatchMapping("/api/submissions/{id}")
  public SubmissionResponse grade(@PathVariable Long id, @Valid @RequestBody GradeRequest request) {
    return submissionService.grade(id, request);
  }

  @Operation(summary = "Решения пользователя с оценками (сам пользователь, администратор)")
  @ApiResponse(responseCode = "200", description = "Страница решений")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы или сортировки")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой пользователь")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @GetMapping("/api/users/{id}/submissions")
  public PageResponse<SubmissionResponse> mySubmissions(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(defaultValue = "id,asc") String sort) {
    return submissionService.mySubmissions(id, PageRequests.of(page, size, sort, SORT_FIELDS));
  }
}
