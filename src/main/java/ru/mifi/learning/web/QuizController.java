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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.QuestionRequest;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.QuizContent;
import ru.mifi.learning.dto.QuizRequest;
import ru.mifi.learning.dto.QuizResponse;
import ru.mifi.learning.dto.QuizUpsertResult;
import ru.mifi.learning.service.QuestionService;
import ru.mifi.learning.service.QuizService;

@Tag(name = "Тесты")
@RestController
@RequiredArgsConstructor
public class QuizController {

  private final QuizService quizService;
  private final QuestionService questionService;

  @Operation(summary = "Создать или заменить тест модуля (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "201", description = "Тест создан")
  @ApiResponse(responseCode = "200", description = "Параметры существующего теста заменены")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Модуль не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PutMapping("/api/modules/{moduleId}/quiz")
  public ResponseEntity<QuizResponse> saveQuiz(
      @PathVariable Long moduleId, @Valid @RequestBody QuizRequest request) {
    QuizUpsertResult result = quizService.saveQuiz(moduleId, request);
    if (!result.created()) {
      return ResponseEntity.ok(result.quiz());
    }
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/quizzes/{id}")
            .buildAndExpand(result.quiz().id())
            .toUri();
    return ResponseEntity.created(location).body(result.quiz());
  }

  @Operation(summary = "Удалить тест модуля без попыток (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Тест удалён с вопросами")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Модуль или тест не найден")
  @ApiResponse(responseCode = "409", description = "Есть попытки (QUIZ_LOCKED)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/api/modules/{moduleId}/quiz")
  public ResponseEntity<Void> deleteQuiz(@PathVariable Long moduleId) {
    quizService.deleteQuiz(moduleId);
    return ResponseEntity.noContent().build();
  }

  @Operation(
      summary =
          "Тест с вопросами: студенту без верных ответов, "
              + "преподавателю и администратору с ними")
  @ApiResponse(responseCode = "200", description = "QuizView для студента, QuizResponse для автора")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не записан на курс или чужой курс")
  @ApiResponse(responseCode = "404", description = "Тест не найден")
  @GetMapping("/api/quizzes/{id}")
  public QuizContent getQuiz(@PathVariable Long id) {
    return quizService.getQuiz(id);
  }

  @Operation(summary = "Добавить вопрос с вариантами (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "201", description = "Вопрос создан")
  @ApiResponse(
      responseCode = "400",
      description = "Невалидные данные или нет верного варианта (INVALID_QUESTION)")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Тест не найден")
  @ApiResponse(responseCode = "409", description = "Есть попытки (QUIZ_LOCKED)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping("/api/quizzes/{id}/questions")
  public ResponseEntity<QuestionResponse> addQuestion(
      @PathVariable Long id, @Valid @RequestBody QuestionRequest request) {
    QuestionResponse created = questionService.addQuestion(id, request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentContextPath()
            .path("/api/questions/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }
}
