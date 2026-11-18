package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Отметка «урок пройден» в рамках записи на курс. */
@Entity
@Table(
    indexes = {@Index(name = "ix_lesson_progress_lesson_id", columnList = "lesson_id")},
    name = "lesson_progress",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_lesson_progress_enrollment_lesson",
            columnNames = {"enrollment_id", "lesson_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class LessonProgress extends BaseEntity {

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "enrollment_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private Enrollment enrollment;

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "lesson_id", nullable = false)
  private Lesson lesson;

  @NotNull
  @Column(name = "completed_at", nullable = false)
  private Instant completedAt;

  public LessonProgress(Enrollment enrollment, Lesson lesson, Instant completedAt) {
    this.enrollment = enrollment;
    this.lesson = lesson;
    this.completedAt = completedAt;
  }
}
