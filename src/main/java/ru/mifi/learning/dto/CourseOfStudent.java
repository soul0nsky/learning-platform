package ru.mifi.learning.dto;

import java.time.Instant;
import ru.mifi.learning.entity.EnrollmentStatus;

/** Строка списка курсов студента; {@code status} хранит статус записи на курс. */
public record CourseOfStudent(
    Long courseId, String title, EnrollmentStatus status, Instant enrolledAt, int progressPercent) {

  /** Для JPQL: счётчики приходят как {@code Long}, процент считается здесь. */
  public CourseOfStudent(
      Long courseId,
      String title,
      EnrollmentStatus status,
      Instant enrolledAt,
      Long completedLessons,
      Long totalLessons) {
    this(courseId, title, status, enrolledAt, ProgressPercent.of(completedLessons, totalLessons));
  }
}
