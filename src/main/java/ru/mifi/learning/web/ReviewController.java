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
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.ReviewRequest;
import ru.mifi.learning.dto.ReviewResponse;
import ru.mifi.learning.service.ReviewService;

@Tag(name = "Отзывы")
@Validated
@RestController
@RequiredArgsConstructor
public class ReviewController {

  private static final Set<String> SORT_FIELDS = Set.of("id");

  private final ReviewService reviewService;

  @Operation(summary = "Отзывы о курсе, новые сверху (открыто всем)")
  @ApiResponse(responseCode = "200", description = "Страница отзывов с авторами")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @GetMapping("/api/courses/{courseId}/reviews")
  public PageResponse<ReviewResponse> list(
      @PathVariable Long courseId,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return reviewService.reviewsOf(courseId, PageRequests.of(page, size, "id,desc", SORT_FIELDS));
  }

  @Operation(summary = "Оставить отзыв о курсе (студент, записанный на курс)")
  @ApiResponse(responseCode = "201", description = "Отзыв создан")
  @ApiResponse(
      responseCode = "400",
      description = "Оценка вне диапазона 1..5 или длинный комментарий")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не студент или не записан (NOT_ENROLLED)")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @ApiResponse(responseCode = "409", description = "Отзыв уже оставлен (ALREADY_REVIEWED)")
  @PreAuthorize("hasRole('STUDENT')")
  @PostMapping("/api/courses/{courseId}/reviews")
  public ResponseEntity<ReviewResponse> create(
      @PathVariable Long courseId, @Valid @RequestBody ReviewRequest request) {
    ReviewResponse created = reviewService.create(courseId, request);
    return ResponseEntity.created(URI.create("/api/reviews/" + created.id())).body(created);
  }

  @Operation(summary = "Отзыв по id (открыт всем, как список отзывов курса)")
  @ApiResponse(responseCode = "200", description = "Отзыв найден")
  @ApiResponse(responseCode = "404", description = "Отзыв не найден")
  @GetMapping("/api/reviews/{id}")
  public ReviewResponse get(@PathVariable Long id) {
    return reviewService.get(id);
  }

  @Operation(summary = "Удалить отзыв (автор, администратор)")
  @ApiResponse(responseCode = "204", description = "Отзыв удалён")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой отзыв")
  @ApiResponse(responseCode = "404", description = "Отзыв не найден")
  @DeleteMapping("/api/reviews/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    reviewService.delete(id);
    return ResponseEntity.noContent().build();
  }
}
