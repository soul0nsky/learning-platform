package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.mifi.learning.dto.CourseStats;
import ru.mifi.learning.dto.StudentPerformance;
import ru.mifi.learning.dto.TopStudent;
import ru.mifi.learning.service.AnalyticsService;

@Tag(name = "Аналитика")
@Validated
@RestController
@RequiredArgsConstructor
public class AnalyticsController {

  private final AnalyticsService analyticsService;

  @Operation(summary = "Статистика курса (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Статистика курса")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не преподаватель этого курса")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @GetMapping("/api/analytics/courses/{courseId}")
  public CourseStats courseStats(@PathVariable Long courseId) {
    return analyticsService.courseStats(courseId);
  }

  @Operation(summary = "Лучшие студенты курса (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Рейтинг по убыванию общего процента")
  @ApiResponse(responseCode = "400", description = "limit вне диапазона 1..50")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не преподаватель этого курса")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @GetMapping("/api/analytics/courses/{courseId}/top-students")
  public List<TopStudent> topStudents(
      @PathVariable Long courseId, @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit) {
    return analyticsService.topStudents(courseId, limit);
  }

  @Operation(summary = "Успеваемость студента по всем курсам (сам студент, администратор)")
  @ApiResponse(responseCode = "200", description = "Успеваемость по курсам")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужие данные")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @GetMapping("/api/analytics/students/{id}")
  public StudentPerformance studentPerformance(@PathVariable Long id) {
    return analyticsService.studentPerformance(id);
  }
}
