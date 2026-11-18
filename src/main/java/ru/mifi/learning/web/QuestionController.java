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
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.QuestionUpdateRequest;
import ru.mifi.learning.service.QuestionService;

@Tag(name = "Вопросы тестов")
@RestController
@RequiredArgsConstructor
public class QuestionController {

  private final QuestionService questionService;

  @Operation(summary = "Вопрос с верными ответами (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Вопрос найден")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Вопрос не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @GetMapping("/api/questions/{id}")
  public QuestionResponse getQuestion(@PathVariable Long id) {
    return questionService.getQuestion(id);
  }

  @Operation(summary = "Изменить вопрос (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Вопрос обновлён")
  @ApiResponse(responseCode = "400", description = "Невалидные данные (INVALID_QUESTION)")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Вопрос не найден")
  @ApiResponse(responseCode = "409", description = "Есть попытки (QUIZ_LOCKED)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PatchMapping("/api/questions/{id}")
  public QuestionResponse update(
      @PathVariable Long id, @Valid @RequestBody QuestionUpdateRequest request) {
    return questionService.updateQuestion(id, request);
  }

  @Operation(summary = "Удалить вопрос (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Вопрос удалён с вариантами")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Вопрос не найден")
  @ApiResponse(responseCode = "409", description = "Есть попытки (QUIZ_LOCKED)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/api/questions/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    questionService.deleteQuestion(id);
    return ResponseEntity.noContent().build();
  }
}
