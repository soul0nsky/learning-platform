package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    indexes = {@Index(name = "ix_course_reviews_student_id", columnList = "student_id")},
    name = "course_reviews",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_course_review_student_course",
            columnNames = {"course_id", "student_id"}))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class CourseReview extends BaseEntity {

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "course_id", nullable = false)
  private Course course;

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "student_id", nullable = false)
  private User student;

  @Setter
  @Min(1)
  @Max(5)
  @Column(nullable = false)
  private int rating;

  @Setter
  @Size(max = 2000)
  @Column(length = 2000)
  private String comment;

  public CourseReview(Course course, User student, int rating, String comment) {
    this.course = course;
    this.student = student;
    this.rating = rating;
    this.comment = comment;
  }
}
