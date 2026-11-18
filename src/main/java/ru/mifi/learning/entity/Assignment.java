package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    indexes = {@Index(name = "ix_assignments_lesson_id", columnList = "lesson_id")},
    name = "assignments")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Assignment extends BaseEntity {

  @Setter(AccessLevel.PACKAGE)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "lesson_id", nullable = false)
  private Lesson lesson;

  @Setter
  @NotBlank
  @Size(max = 200)
  @Column(nullable = false, length = 200)
  private String title;

  @Setter
  @Column(columnDefinition = "TEXT")
  private String description;

  @Setter
  @Column(name = "due_date")
  private Instant dueDate;

  @Setter
  @Min(1)
  @Max(1000)
  @Column(name = "max_score", nullable = false)
  private int maxScore = 100;

  /** Без cascade: решения принадлежат студентам, пока они есть, задание не удалить. */
  @OneToMany(mappedBy = "assignment", fetch = FetchType.LAZY)
  private List<Submission> submissions = new ArrayList<>();

  public Assignment(String title, int maxScore) {
    this.title = title;
    this.maxScore = maxScore;
  }
}
