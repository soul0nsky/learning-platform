package ru.mifi.learning.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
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
import org.hibernate.validator.constraints.URL;

@Entity
@Table(
    indexes = {@Index(name = "ix_lessons_module_id", columnList = "module_id")},
    name = "lessons")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Lesson extends BaseEntity {

  @Setter(AccessLevel.PACKAGE)
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "module_id", nullable = false)
  private CourseModule module;

  @Setter
  @NotBlank
  @Size(max = 200)
  @Column(nullable = false, length = 200)
  private String title;

  @Setter
  @Column(columnDefinition = "TEXT")
  private String content;

  @Setter
  @URL
  @Size(max = 500)
  @Column(name = "video_url", length = 500)
  private String videoUrl;

  @Setter
  @Min(0)
  @Column(name = "order_index", nullable = false)
  private int orderIndex;

  @OneToMany(
      mappedBy = "lesson",
      fetch = FetchType.LAZY,
      cascade = CascadeType.ALL,
      orphanRemoval = true)
  private List<Assignment> assignments = new ArrayList<>();

  public Lesson(String title, int orderIndex) {
    this.title = title;
    this.orderIndex = orderIndex;
  }

  public void addAssignment(Assignment assignment) {
    assignments.add(assignment);
    assignment.setLesson(this);
  }

  public void removeAssignment(Assignment assignment) {
    assignments.remove(assignment);
    assignment.setLesson(null);
  }
}
