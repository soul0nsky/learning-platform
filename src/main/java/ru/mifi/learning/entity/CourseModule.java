package ru.mifi.learning.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Модуль курса. Называется не {@code Module}: имя затеняет {@code java.lang.Module}. */
@Entity
@Table(
    indexes = {@Index(name = "ix_modules_course_id", columnList = "course_id")},
    name = "modules")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseModule extends BaseEntity {

  @Setter(AccessLevel.PACKAGE)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_id", nullable = false)
  private Course course;

  @Setter
  @NotBlank
  @Size(max = 200)
  @Column(nullable = false, length = 200)
  private String title;

  @Setter
  @Size(max = 2000)
  @Column(length = 2000)
  private String description;

  /** Без UNIQUE: перестановка двух модулей в одной транзакции иначе нарушила бы ограничение. */
  @Setter
  @Min(0)
  @Column(name = "order_index", nullable = false)
  private int orderIndex;

  @OneToMany(
      mappedBy = "module",
      fetch = FetchType.LAZY,
      cascade = CascadeType.ALL,
      orphanRemoval = true)
  @OrderBy("orderIndex ASC, id ASC")
  private List<Lesson> lessons = new ArrayList<>();

  /**
   * Связью владеет модуль: так она ленивая (у обратной стороны один-к-одному ленивости нет).
   * Уникальность {@code quiz_id} Hibernate задаёт сам для любого {@code @OneToOne}; одноимённый
   * {@code @UniqueConstraint} на этой колонке он отбрасывает.
   */
  @OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
  @JoinColumn(name = "quiz_id")
  private Quiz quiz;

  public CourseModule(String title, int orderIndex) {
    this.title = title;
    this.orderIndex = orderIndex;
  }

  public void addLesson(Lesson lesson) {
    lessons.add(lesson);
    lesson.setModule(this);
  }

  public void removeLesson(Lesson lesson) {
    lessons.remove(lesson);
    lesson.setModule(null);
  }

  public void setQuiz(Quiz quiz) {
    this.quiz = quiz;
  }
}
