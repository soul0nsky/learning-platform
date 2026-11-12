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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import ru.mifi.learning.dto.CourseCreateRequest;
import ru.mifi.learning.dto.CourseDetails;
import ru.mifi.learning.dto.CourseSummary;
import ru.mifi.learning.dto.CourseTagsRequest;
import ru.mifi.learning.dto.CourseTagsResponse;
import ru.mifi.learning.dto.CourseUpdateRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.service.CourseService;

@Tag(name = "Курсы")
@Validated
@RestController
@RequestMapping("/api/courses")
@RequiredArgsConstructor
public class CourseController {

  private static final Set<String> SORT_FIELDS =
      Set.of("id", "title", "startDate", "durationWeeks", "createdAt");

  private final CourseService courseService;

  @Operation(summary = "Каталог курсов с фильтрами и страницами (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Страница курсов")
  @ApiResponse(responseCode = "400", description = "Неверные параметры страницы или сортировки")
  @GetMapping
  public PageResponse<CourseSummary> list(
      @RequestParam(required = false) Long categoryId,
      @RequestParam(required = false) String tag,
      @RequestParam(required = false) Long teacherId,
      @RequestParam(required = false) String q,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
      @RequestParam(defaultValue = "id,asc") String sort) {
    return courseService.list(
        categoryId, tag, teacherId, q, PageRequests.of(page, size, sort, SORT_FIELDS));
  }

  @Operation(summary = "Курс со структурой: модули, уроки, тест модуля (открыт всем)")
  @ApiResponse(responseCode = "200", description = "Курс со структурой")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @GetMapping("/{id}")
  public CourseDetails get(@PathVariable Long id) {
    return courseService.getDetails(id);
  }

  @Operation(summary = "Создать курс: преподаватель себе, администратор с teacherId")
  @ApiResponse(responseCode = "201", description = "Курс создан")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Нужна роль TEACHER или ADMIN")
  @ApiResponse(responseCode = "404", description = "Категория, преподаватель или тег не найдены")
  @ApiResponse(responseCode = "422", description = "teacherId указывает не на TEACHER")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PostMapping
  public ResponseEntity<CourseDetails> create(@Valid @RequestBody CourseCreateRequest request) {
    CourseDetails created = courseService.create(request);
    URI location =
        ServletUriComponentsBuilder.fromCurrentRequest()
            .path("/{id}")
            .buildAndExpand(created.id())
            .toUri();
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Изменить курс и преподавателя (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Курс обновлён")
  @ApiResponse(responseCode = "400", description = "Невалидные данные")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Курс, категория или преподаватель не найдены")
  @ApiResponse(responseCode = "409", description = "Устаревшая версия (STALE_VERSION)")
  @ApiResponse(responseCode = "422", description = "teacherId указывает не на TEACHER")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PatchMapping("/{id}")
  public CourseDetails update(
      @PathVariable Long id, @Valid @RequestBody CourseUpdateRequest request) {
    return courseService.update(id, request);
  }

  @Operation(summary = "Удалить курс без данных студентов (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Курс удалён вместе со структурой")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @ApiResponse(
      responseCode = "409",
      description = "Есть данные студентов (COURSE_HAS_LEARNING_DATA)")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @DeleteMapping("/{id}")
  public ResponseEntity<Void> delete(@PathVariable Long id) {
    courseService.delete(id);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "Заменить набор тегов курса (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Новый набор тегов")
  @ApiResponse(responseCode = "400", description = "Невалидное тело")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужой курс")
  @ApiResponse(responseCode = "404", description = "Курс или тег не найдены")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @PutMapping("/{id}/tags")
  public CourseTagsResponse replaceTags(
      @PathVariable Long id, @Valid @RequestBody CourseTagsRequest request) {
    return courseService.replaceTags(id, request);
  }
}
