package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.HashSet;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "tags",
    uniqueConstraints = @UniqueConstraint(name = "uk_tags_name", columnNames = "name"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Tag extends BaseEntity {

  @Setter
  @NotBlank
  @Size(max = 50)
  @Column(nullable = false, length = 50)
  private String name;

  /** Обратная сторона; связью владеет {@link Course#getTags()}. */
  @ManyToMany(mappedBy = "tags", fetch = FetchType.LAZY)
  private Set<Course> courses = new HashSet<>();

  public Tag(String name) {
    this.name = name;
  }
}
