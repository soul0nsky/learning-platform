package ru.mifi.learning.dto;

import java.time.Instant;
import ru.mifi.learning.entity.EnrollmentStatus;

/** Строка списка студентов курса; собирается JPQL-запросом {@code select new}. */
public record StudentInCourse(
    Long studentId,
    String name,
    String email,
    EnrollmentStatus status,
    Instant enrolledAt,
    int progressPercent) {

  /** Для JPQL: счётчики приходят как {@code Long}, процент считается здесь. */
  public StudentInCourse(
      Long studentId,
      String name,
      String email,
      EnrollmentStatus status,
      Instant enrolledAt,
      Long completedLessons,
      Long totalLessons) {
    this(
        studentId,
        name,
        email,
        status,
        enrolledAt,
        ProgressPercent.of(completedLessons, totalLessons));
  }
}
