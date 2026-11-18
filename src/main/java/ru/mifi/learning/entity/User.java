package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Пользователь системы. Профиля здесь нет: обратная сторона один-к-одному не бывает ленивой,
 * поэтому профиль читается через {@code ProfileRepository.findById(userId)}.
 */
@Entity
@Table(
    name = "users",
    uniqueConstraints = @UniqueConstraint(name = "uk_users_email", columnNames = "email"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class User extends BaseEntity {

  @Setter
  @NotBlank
  @Size(max = 100)
  @Column(nullable = false, length = 100)
  private String name;

  @NotBlank
  @Email
  @Size(max = 255)
  @Column(nullable = false, length = 255)
  private String email;

  @Setter
  @NotBlank
  @Column(name = "password_hash", nullable = false)
  private String passwordHash;

  @Setter
  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private Role role;

  @OneToMany(mappedBy = "teacher", fetch = FetchType.LAZY)
  private List<Course> coursesTaught = new ArrayList<>();

  @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
  private List<Enrollment> enrollments = new ArrayList<>();

  @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
  private List<Submission> submissions = new ArrayList<>();

  @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
  private List<QuizSubmission> quizSubmissions = new ArrayList<>();

  @OneToMany(mappedBy = "student", fetch = FetchType.LAZY)
  private List<CourseReview> reviews = new ArrayList<>();

  public User(String name, String email, String passwordHash, Role role) {
    this.name = name;
    this.email = normalize(email);
    this.passwordHash = passwordHash;
    this.role = role;
  }

  public void setEmail(String email) {
    this.email = normalize(email);
  }

  private static String normalize(String email) {
    return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
  }
}
