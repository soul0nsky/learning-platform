package ru.mifi.learning.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import ru.mifi.learning.dto.CreateUserRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.RegisterRequest;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.ProfileRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.support.AbstractIntegrationTest;
import ru.mifi.learning.support.TestData;

class UserServiceIT extends AbstractIntegrationTest {

  @Autowired UserService userService;
  @Autowired EnrollmentRepository enrollmentRepository;
  @Autowired SubmissionRepository submissionRepository;
  @Autowired CourseReviewRepository reviewRepository;
  @MockitoSpyBean ProfileRepository spiedProfileRepository;

  @Test
  @DisplayName("регистрация создаёт пользователя и пустой профиль с тем же id")
  void register_createsUserAndProfileInOneTransaction() {
    // arrange
    RegisterRequest request = new RegisterRequest("Anna", "anna@example.com", PASSWORD);

    // act
    UserResponse response = userService.register(request);

    // assert
    User user = userRepository.findById(response.id()).orElseThrow();
    assertThat(user.getRole()).isEqualTo(Role.STUDENT);
    assertThat(user.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
    assertThat(profileRepository.findById(response.id())).isPresent();
    assertThat(profileRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("сбой при сохранении профиля откатывает и пользователя")
  void register_profileSaveFails_rollsBackUser() {
    // arrange
    doThrow(new IllegalStateException("profile failure")).when(spiedProfileRepository).save(any());

    // act + assert
    assertThatThrownBy(
            () -> userService.register(new RegisterRequest("Anna", "anna@example.com", PASSWORD)))
        .isInstanceOf(IllegalStateException.class);
    assertThat(userRepository.count()).isZero();
  }

  @Test
  @DisplayName("e-mail приводится к нижнему регистру до проверки дубля")
  void register_emailInOtherCase_throwsEmailTaken() {
    // arrange
    userService.register(new RegisterRequest("Anna", "anna@example.com", PASSWORD));

    // act + assert
    assertThatThrownBy(
            () ->
                userService.register(new RegisterRequest("Anna 2", " ANNA@Example.com ", PASSWORD)))
        .isInstanceOfSatisfying(
            ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("EMAIL_TAKEN"));
  }

  @Test
  @DisplayName("администратор создаёт пользователя с ролью TEACHER")
  void create_teacherRole_savesRoleAndProfile() {
    // arrange
    CreateUserRequest request =
        new CreateUserRequest("Tom", "tom@example.com", PASSWORD, Role.TEACHER);

    // act
    UserResponse response = userService.create(request);

    // assert
    assertThat(response.role()).isEqualTo(Role.TEACHER);
    assertThat(profileRepository.findById(response.id())).isPresent();
  }

  @Test
  @DisplayName("список фильтруется по роли и режется на страницы")
  void list_roleFilter_returnsOnlyThatRolePaged() {
    // arrange
    saveUser(Role.STUDENT);
    saveUser(Role.STUDENT);
    saveUser(Role.STUDENT);
    saveUser(Role.TEACHER);

    // act
    PageResponse<UserResponse> students = userService.list(Role.STUDENT, PageRequest.of(0, 2));
    PageResponse<UserResponse> all = userService.list(null, PageRequest.of(0, 10));

    // assert
    assertThat(students.totalElements()).isEqualTo(3);
    assertThat(students.content()).hasSize(2).allMatch(user -> user.role() == Role.STUDENT);
    assertThat(students.totalPages()).isEqualTo(2);
    assertThat(all.totalElements()).isEqualTo(4);
  }

  @Test
  @DisplayName("пользователь без данных удаляется вместе с профилем")
  void delete_userWithoutData_removesUserAndProfile() {
    // arrange
    User user = saveUser(Role.STUDENT);

    // act
    userService.delete(user.getId());

    // assert
    assertThat(userRepository.existsById(user.getId())).isFalse();
    assertThat(profileRepository.existsById(user.getId())).isFalse();
  }

  @Test
  @DisplayName("удаление несуществующего пользователя бросает NotFoundException")
  void delete_unknownId_throwsNotFound() {
    assertThatThrownBy(() -> userService.delete(999L))
        .isInstanceOfSatisfying(
            NotFoundException.class, e -> assertThat(e.getCode()).isEqualTo("USER_NOT_FOUND"));
  }

  @Test
  @DisplayName("преподаватель с курсом не удаляется: USER_HAS_DATA")
  void delete_teacherWithCourse_throwsUserHasData() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    saveCourse(teacher);

    // act + assert
    assertUserHasData(teacher);
  }

  @Test
  @DisplayName("студент с записью на курс не удаляется: USER_HAS_DATA")
  void delete_studentWithEnrollment_throwsUserHasData() {
    // arrange
    Course course = saveCourse(saveUser(Role.TEACHER));
    User student = saveUser(Role.STUDENT);
    enrollmentRepository.save(TestData.enrollment(student, course));

    // act + assert
    assertUserHasData(student);
  }

  @Test
  @DisplayName("студент с решением задания не удаляется: USER_HAS_DATA")
  void delete_studentWithSubmission_throwsUserHasData() {
    // arrange
    Course course = saveCourse(saveUser(Role.TEACHER));
    User student = saveUser(Role.STUDENT);
    var assignment = course.getModules().get(0).getLessons().get(0).getAssignments().get(0);
    submissionRepository.save(TestData.submission(assignment, student));

    // act + assert
    assertUserHasData(student);
  }

  @Test
  @DisplayName("студент с отзывом не удаляется: USER_HAS_DATA")
  void delete_studentWithReview_throwsUserHasData() {
    // arrange
    Course course = saveCourse(saveUser(Role.TEACHER));
    User student = saveUser(Role.STUDENT);
    reviewRepository.save(new CourseReview(course, student, 5, "good"));

    // act + assert
    assertUserHasData(student);
  }

  private void assertUserHasData(User user) {
    assertThatThrownBy(() -> userService.delete(user.getId()))
        .isInstanceOfSatisfying(
            ConflictException.class, e -> assertThat(e.getCode()).isEqualTo("USER_HAS_DATA"));
    assertThat(userRepository.existsById(user.getId())).isTrue();
  }
}
