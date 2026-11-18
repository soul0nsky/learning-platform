package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.QuizResultResponse;
import ru.mifi.learning.dto.QuizSubmissionResponse;
import ru.mifi.learning.dto.TakeQuizRequest;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.QuizAttemptService;

@Tag(name = "Попытки тестов")
@Validated
@RestController
@RequiredArgsConstructor
public class QuizSubmissionController {

  private static final Set<String> SORT_FIELDS = Set.of("id", "takenAt", "percent", "attemptNo");

  private final QuizAttemptService attemptService;
  private final CurrentUser currentUser;

  @Operation(summary = "Пройти тест (записанный студент)")
  @ApiResponse(responseCode = "201", description = "Попытка сохранена, баллы и passed посчитаны")
  @ApiResponse(responseCode = "400", description = "Вопрос или вариант не из этого теста")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не студент или не записан (NOT_ENROLLED)")
  @ApiResponse(responseCode = "404", description = "Тест не найден")
  @ApiResponse(responseCode = "409", description = "Лимит попыток исчерпан (ATTEMPTS_EXCEEDED)")
  @PreAuthorize("hasRole('STUDENT')")
  @PostMapping("/api/quizzes/{id}/submissions")
  public ResponseEntity<QuizResultResponse> take(
      @PathVariable Long id, @Valid @RequestBody TakeQuizRequest request) {
    QuizResultResponse result = attemptService.takeQuiz(id, request.answers());
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/users/{studentId}/quiz-submissions")
            .buildAndExpand(currentUser.id())
            .toUri();
    return ResponseEntity.created(location).body(result);
  }

  @Operation(summary = "Попытки теста (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Страница попыток")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы или сортировки")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс или студент")
  @ApiResponse(responseCode = "404", description = "Тест не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @GetMapping("/api/quizzes/{id}/submissions")
  public PageResponse<QuizSubmissionResponse> byQuiz(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(defaultValue = "takenAt,desc") String sort) {
    return attemptService.submissionsOfQuiz(id, PageRequests.of(page, size, sort, SORT_FIELDS));
  }

  @Operation(summary = "Попытки студента по всем тестам (сам студент, администратор)")
  @ApiResponse(responseCode = "200", description = "Страница попыток")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы или сортировки")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой пользователь")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @GetMapping("/api/users/{id}/quiz-submissions")
  public PageResponse<QuizSubmissionResponse> byStudent(
      @PathVariable Long id,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(defaultValue = "takenAt,desc") String sort) {
    return attemptService.submissionsOfStudent(id, PageRequests.of(page, size, sort, SORT_FIELDS));
  }
}
