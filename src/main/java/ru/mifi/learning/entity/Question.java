package ru.mifi.learning.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    indexes = {@Index(name = "ix_questions_quiz_id", columnList = "quiz_id")},
    name = "questions")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Question extends BaseEntity {

  @Setter(AccessLevel.PACKAGE)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "quiz_id", nullable = false)
  private Quiz quiz;

  @Setter
  @NotBlank
  @Column(nullable = false, columnDefinition = "TEXT")
  private String text;

  @Setter
  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private QuestionType type;

  @Setter
  @Min(1)
  @Max(100)
  @Column(nullable = false)
  private int points = 1;

  @Setter
  @Column(nullable = false)
  private int position;

  @OneToMany(
      mappedBy = "question",
      fetch = FetchType.LAZY,
      cascade = CascadeType.ALL,
      orphanRemoval = true)
  @OrderBy("position ASC, id ASC")
  private List<AnswerOption> options = new ArrayList<>();

  public Question(String text, QuestionType type, int points, int position) {
    this.text = text;
    this.type = type;
    this.points = points;
    this.position = position;
  }

  public void addOption(AnswerOption option) {
    options.add(option);
    option.setQuestion(this);
  }

  public void removeOption(AnswerOption option) {
    options.remove(option);
    option.setQuestion(null);
  }
}
