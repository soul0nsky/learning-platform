package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Попытка прохождения теста; выбранные варианты хранятся в таблице связи. */
@Entity
@Table(
    indexes = {@Index(name = "ix_quiz_submissions_student_id", columnList = "student_id")},
    name = "quiz_submissions",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_quiz_submission_attempt",
            columnNames = {"quiz_id", "student_id", "attempt_no"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class QuizSubmission extends BaseEntity {

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "quiz_id", nullable = false)
  private Quiz quiz;

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_id", nullable = false)
  private User student;

  @Min(1)
  @Column(name = "attempt_no", nullable = false)
  private int attemptNo;

  @Min(0)
  @Column(nullable = false)
  private int score;

  @Min(0)
  @Column(name = "max_score", nullable = false)
  private int maxScore;

  @Min(0)
  @Max(100)
  @Column(nullable = false)
  private int percent;

  @Column(nullable = false)
  private boolean passed;

  @NotNull
  @Column(name = "taken_at", nullable = false)
  private Instant takenAt;

  /** Без cascade REMOVE: варианты принадлежат вопросам, удаление попытки их не трогает. */
  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "quiz_submission_answers",
      joinColumns = @JoinColumn(name = "quiz_submission_id"),
      inverseJoinColumns = @JoinColumn(name = "answer_option_id"),
      indexes =
          @Index(
              name = "ix_quiz_submission_answers_answer_option_id",
              columnList = "answer_option_id"))
  private Set<AnswerOption> selectedOptions = new HashSet<>();

  public QuizSubmission(
      Quiz quiz,
      User student,
      int attemptNo,
      int score,
      int maxScore,
      int percent,
      boolean passed,
      Instant takenAt) {
    this.quiz = quiz;
    this.student = student;
    this.attemptNo = attemptNo;
    this.score = score;
    this.maxScore = maxScore;
    this.percent = percent;
    this.passed = passed;
    this.takenAt = takenAt;
  }
}
