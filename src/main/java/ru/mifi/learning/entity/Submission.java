package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Решение студента: связь многие-ко-многим между User и Assignment, оформленная сущностью. */
@Entity
@Table(
    indexes = {@Index(name = "ix_submissions_student_id", columnList = "student_id")},
    name = "submissions",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_submission_assignment_student",
            columnNames = {"assignment_id", "student_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Submission extends BaseEntity {

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "assignment_id", nullable = false)
  private Assignment assignment;

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_id", nullable = false)
  private User student;

  @Setter
  @NotBlank
  @Column(nullable = false, columnDefinition = "TEXT")
  private String content;

  @NotNull
  @Column(name = "submitted_at", nullable = false)
  private Instant submittedAt;

  @Column(nullable = false)
  private boolean late;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private SubmissionStatus status = SubmissionStatus.SUBMITTED;

  /** Диапазон 0..maxScore проверяет сервис: предел задан в задании, а не здесь. */
  private Integer score;

  @Column(columnDefinition = "TEXT")
  private String feedback;

  @Column(name = "graded_at")
  private Instant gradedAt;

  public Submission(
      Assignment assignment, User student, String content, Instant submittedAt, boolean late) {
    this.assignment = assignment;
    this.student = student;
    this.content = content;
    this.submittedAt = submittedAt;
    this.late = late;
  }

  public void grade(int score, String feedback, Instant gradedAt) {
    this.score = score;
    this.feedback = feedback;
    this.gradedAt = gradedAt;
    this.status = SubmissionStatus.GRADED;
  }
}
