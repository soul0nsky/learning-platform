package ru.mifi.learning.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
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
import ru.mifi.learning.dto.CourseOfStudent;
import ru.mifi.learning.dto.EnrollRequest;
import ru.mifi.learning.dto.EnrollmentResponse;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.StudentInCourse;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.service.EnrollmentService;

@Tag(name = "Записи на курсы")
@Validated
@RestController
@RequiredArgsConstructor
public class EnrollmentController {

  private final EnrollmentService enrollmentService;

  @Operation(summary = "Записаться на курс (студент сам, администратор за студента)")
  @ApiResponse(responseCode = "201", description = "Запись создана")
  @ApiResponse(responseCode = "400", description = "Администратор не указал studentId")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Запись другого пользователя без прав")
  @ApiResponse(responseCode = "404", description = "Курс или пользователь не найден")
  @ApiResponse(responseCode = "409", description = "Уже записан (ALREADY_ENROLLED)")
  @ApiResponse(responseCode = "422", description = "Пользователь не студент (NOT_A_STUDENT)")
  @PostMapping("/api/courses/{courseId}/enrollments")
  public ResponseEntity<EnrollmentResponse> enroll(
      @PathVariable Long courseId, @RequestBody(required = false) EnrollRequest request) {
    EnrollmentResponse created =
        enrollmentService.enrollStudent(courseId, request == null ? null : request.studentId());
    URI location = URI.create("/api/courses/" + courseId + "/enrollments/" + created.studentId());
    return ResponseEntity.created(location).body(created);
  }

  @Operation(summary = "Запись на курс (студент сам, преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Запись найдена")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужая запись без прав")
  @ApiResponse(responseCode = "404", description = "Курс или запись не найдены")
  @GetMapping("/api/courses/{courseId}/enrollments/{studentId}")
  public EnrollmentResponse get(@PathVariable Long courseId, @PathVariable Long studentId) {
    return enrollmentService.get(courseId, studentId);
  }

  @Operation(summary = "Отписаться от курса (студент сам, преподаватель курса, администратор)")
  @ApiResponse(responseCode = "204", description = "Запись удалена вместе с прогрессом")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужая запись без прав")
  @ApiResponse(responseCode = "404", description = "Курс или запись не найдены")
  @ApiResponse(responseCode = "409", description = "Курс завершён (ENROLLMENT_COMPLETED)")
  @DeleteMapping("/api/courses/{courseId}/enrollments/{studentId}")
  public ResponseEntity<Void> unenroll(@PathVariable Long courseId, @PathVariable Long studentId) {
    enrollmentService.unenroll(courseId, studentId);
    return ResponseEntity.noContent().build();
  }

  @Operation(summary = "Студенты курса с прогрессом (преподаватель курса, администратор)")
  @ApiResponse(responseCode = "200", description = "Страница студентов")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Не преподаватель этого курса")
  @ApiResponse(responseCode = "404", description = "Курс не найден")
  @PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")
  @GetMapping("/api/courses/{courseId}/students")
  public PageResponse<StudentInCourse> students(
      @PathVariable Long courseId,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return enrollmentService.students(courseId, PageRequest.of(page, size));
  }

  @Operation(summary = "Курсы студента с прогрессом (сам студент, администратор)")
  @ApiResponse(responseCode = "200", description = "Страница курсов")
  @ApiResponse(responseCode = "400", description = "Неверный статус или параметры страницы")
  @ApiResponse(responseCode = "401", description = "Нет или неверный токен")
  @ApiResponse(responseCode = "403", description = "Чужие курсы")
  @ApiResponse(responseCode = "404", description = "Пользователь не найден")
  @GetMapping("/api/users/{id}/courses")
  public PageResponse<CourseOfStudent> coursesOf(
      @PathVariable Long id,
      @RequestParam(required = false) EnrollmentStatus status,
      @RequestParam(defaultValue = "0") @Min(0) int page,
      @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
    return enrollmentService.coursesOf(id, status, PageRequest.of(page, size));
  }
}
