package ru.mifi.learning.security;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.exception.ForbiddenActionException;
import ru.mifi.learning.repository.EnrollmentRepository;

/** Правила «чей ресурс», требующие данных из БД; одно место вместо {@code if} в каждом сервисе. */
@Component
@RequiredArgsConstructor
public class AccessPolicy {

  private final CurrentUser currentUser;
  private final EnrollmentRepository enrollmentRepository;

  public void requireSelfOrAdmin(Long userId) {
    if (!currentUser.isAdmin() && !currentUser.id().equals(userId)) {
      throw new AccessDeniedException("Доступно только владельцу ресурса или администратору");
    }
  }

  public void requireCourseTeacherOrAdmin(Course course) {
    // getId() у прокси преподавателя не инициализирует его и не требует сессии.
    if (!currentUser.isAdmin() && !currentUser.id().equals(course.getTeacher().getId())) {
      throw new ForbiddenActionException(
          "NOT_COURSE_TEACHER", "Операция доступна только преподавателю этого курса");
    }
  }

  public void requireEnrolled(Course course) {
    if (!enrollmentRepository.existsByStudentIdAndCourseId(currentUser.id(), course.getId())) {
      throw new ForbiddenActionException("NOT_ENROLLED", "Студент не записан на этот курс");
    }
  }
}
