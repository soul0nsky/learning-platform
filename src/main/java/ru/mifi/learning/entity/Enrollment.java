package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Запись студента на курс: связь многие-ко-многим между User и Course, оформленная сущностью. */
@Entity
@Table(
    indexes = {@Index(name = "ix_enrollments_course_id", columnList = "course_id")},
    name = "enrollments",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_enrollment_student_course",
            columnNames = {"user_id", "course_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Enrollment extends BaseEntity {

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  private User student;

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_id", nullable = false)
  private Course course;

  @NotNull
  @Column(name = "enrolled_at", nullable = false)
  private Instant enrolledAt;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private EnrollmentStatus status = EnrollmentStatus.ACTIVE;

  @Column(name = "completed_at")
  private Instant completedAt;

  /** Без cascade: строки прогресса удаляет база ({@code @OnDelete} на {@link LessonProgress}). */
  @OneToMany(mappedBy = "enrollment", fetch = FetchType.LAZY)
  private List<LessonProgress> progress = new ArrayList<>();

  public Enrollment(User student, Course course, Instant enrolledAt) {
    this.student = student;
    this.course = course;
    this.enrolledAt = enrolledAt;
  }

  public void complete(Instant completedAt) {
    this.status = EnrollmentStatus.COMPLETED;
    this.completedAt = completedAt;
  }
}
