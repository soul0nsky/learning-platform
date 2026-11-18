package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    indexes = {@Index(name = "ix_answer_options_question_id", columnList = "question_id")},
    name = "answer_options")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class AnswerOption extends BaseEntity {

  @Setter(AccessLevel.PACKAGE)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "question_id", nullable = false)
  private Question question;

  @Setter
  @NotBlank
  @Size(max = 1000)
  @Column(nullable = false, length = 1000)
  private String text;

  @Setter
  @Column(nullable = false)
  private boolean correct;

  @Setter
  @Column(nullable = false)
  private int position;

  public AnswerOption(String text, boolean correct, int position) {
    this.text = text;
    this.correct = correct;
    this.position = position;
  }
}
