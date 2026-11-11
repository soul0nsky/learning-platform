package ru.mifi.learning.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Тест модуля. Обратного поля на модуль нет, связью владеет {@link CourseModule}. */
@Entity
@Table(name = "quizzes")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Quiz extends BaseEntity {

  @Setter
  @NotBlank
  @Size(max = 200)
  @Column(nullable = false, length = 200)
  private String title;

  @Setter
  @Min(1)
  @Max(300)
  @Column(name = "time_limit_minutes")
  private Integer timeLimitMinutes;

  @Setter
  @Min(0)
  @Max(100)
  @Column(name = "passing_score_percent", nullable = false)
  private int passingScorePercent = 60;

  /** {@code null}: число попыток не ограничено. */
  @Setter
  @Min(1)
  @Column(name = "max_attempts")
  private Integer maxAttempts;

  @OneToMany(
      mappedBy = "quiz",
      fetch = FetchType.LAZY,
      cascade = CascadeType.ALL,
      orphanRemoval = true)
  @OrderBy("position ASC, id ASC")
  private List<Question> questions = new ArrayList<>();

  public Quiz(String title) {
    this.title = title;
  }

  public void addQuestion(Question question) {
    questions.add(question);
    question.setQuiz(this);
  }

  public void removeQuestion(Question question) {
    questions.remove(question);
    question.setQuiz(null);
  }
}
