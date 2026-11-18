package ru.mifi.learning.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.Hibernate;

@Entity
@Table(
    indexes = {
      @Index(name = "ix_courses_category_id", columnList = "category_id"),
      @Index(name = "ix_courses_teacher_id", columnList = "teacher_id")
    },
    name = "courses")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Course extends BaseEntity {

  @Setter
  @NotBlank
  @Size(max = 200)
  @Column(nullable = false, length = 200)
  private String title;

  @Setter
  @Column(columnDefinition = "TEXT")
  private String description;

  @Setter
  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "category_id", nullable = false)
  private Category category;

  @Setter
  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "teacher_id", nullable = false)
  private User teacher;

  @Setter
  @Min(1)
  @Max(52)
  @Column(name = "duration_weeks")
  private Integer durationWeeks;

  @Setter
  @Column(name = "start_date")
  private LocalDate startDate;

  /**
   * Сравнение с версией из запроса делает сервис: присвоенное вручную значение Hibernate
   * игнорирует.
   */
  @Version private Long version;

  @OneToMany(
      mappedBy = "course",
      fetch = FetchType.LAZY,
      cascade = CascadeType.ALL,
      orphanRemoval = true)
  @OrderBy("orderIndex ASC, id ASC")
  private List<CourseModule> modules = new ArrayList<>();

  @ManyToMany(fetch = FetchType.LAZY)
  @JoinTable(
      name = "course_tag",
      joinColumns = @JoinColumn(name = "course_id"),
      inverseJoinColumns = @JoinColumn(name = "tag_id"),
      indexes = @Index(name = "ix_course_tag_tag_id", columnList = "tag_id"))
  private Set<Tag> tags = new HashSet<>();

  @OneToMany(mappedBy = "course", fetch = FetchType.LAZY)
  private List<Enrollment> enrollments = new ArrayList<>();

  @OneToMany(mappedBy = "course", fetch = FetchType.LAZY)
  private List<CourseReview> reviews = new ArrayList<>();

  public Course(String title, Category category, User teacher) {
    this.title = title;
    this.category = category;
    this.teacher = teacher;
  }

  public void addModule(CourseModule module) {
    modules.add(module);
    module.setCourse(this);
  }

  public void removeModule(CourseModule module) {
    modules.remove(module);
    module.setCourse(null);
  }

  public void addTag(Tag tag) {
    tags.add(tag);
    // обратную коллекцию не трогаем, если она не загружена: иначе обращение к ней потянет все курсы
    // тега
    if (Hibernate.isInitialized(tag.getCourses())) {
      tag.getCourses().add(this);
    }
  }

  public void removeTag(Tag tag) {
    tags.remove(tag);
    if (Hibernate.isInitialized(tag.getCourses())) {
      tag.getCourses().remove(this);
    }
  }
}
