package ru.mifi.learning.dto;

import ru.mifi.learning.entity.EnrollmentStatus;

/** Успеваемость студента по одному курсу; {@code status} хранит статус записи на курс. */
public record CoursePerformance(
    Long courseId,
    String title,
    EnrollmentStatus status,
    int progressPercent,
    Double avgAssignmentPercent,
    Double avgBestQuizPercent) {

  /** Для JPQL: счётчики приходят как {@code Long}, лучшие попытки досчитывает сервис. */
  public CoursePerformance(
      Long courseId,
      String title,
      EnrollmentStatus status,
      Long completedLessons,
      Long totalLessons,
      Double avgAssignmentPercent) {
    this(
        courseId,
        title,
        status,
        ProgressPercent.of(completedLessons, totalLessons),
        avgAssignmentPercent,
        null);
  }
}
