package ru.mifi.learning.service.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.StudentEnrolledEvent;
import ru.mifi.learning.exception.BusinessRuleException;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.UnprocessableException;
import ru.mifi.learning.mapper.EnrollmentMapper;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.impl.EnrollmentServiceImpl;

@ExtendWith(MockitoExtension.class)
class EnrollmentServiceImplTest {

  private static final long COURSE_ID = 10L;
  private static final long STUDENT_ID = 7L;

  @Mock EnrollmentRepository enrollmentRepository;
  @Mock CourseRepository courseRepository;
  @Mock UserRepository userRepository;
  @Mock EnrollmentMapper enrollmentMapper;
  @Mock AccessPolicy accessPolicy;
  @Mock CurrentUser currentUser;
  @Mock ApplicationEventPublisher eventPublisher;

  @InjectMocks EnrollmentServiceImpl service;

  Course course;

  @BeforeEach
  void setUp() {
    User teacher = withId(new User("Teacher", "t@example.com", "hash", Role.TEACHER), 1L);
    course = withId(new Course("Java", null, teacher), COURSE_ID);
    when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
  }

  @Test
  @DisplayName("запись преподавателя на курс отклоняется с 422 NOT_A_STUDENT")
  void enrollStudent_userIsNotStudent_throwsNotAStudent() {
    // arrange
    User teacher = withId(new User("Teacher", "other@example.com", "hash", Role.TEACHER), 5L);
    when(userRepository.findById(5L)).thenReturn(Optional.of(teacher));

    // act + assert
    assertThatThrownBy(() -> service.enrollStudent(COURSE_ID, 5L))
        .isInstanceOfSatisfying(
            UnprocessableException.class,
            ex -> assertThat(ex.getCode()).isEqualTo("NOT_A_STUDENT"));
    verify(enrollmentRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("повторная запись отклоняется с 409 ALREADY_ENROLLED, не доходя до сохранения")
  void enrollStudent_alreadyEnrolled_throwsAlreadyEnrolled() {
    // arrange
    when(userRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student()));
    when(enrollmentRepository.existsByStudentIdAndCourseId(STUDENT_ID, COURSE_ID)).thenReturn(true);

    // act + assert
    assertThatThrownBy(() -> service.enrollStudent(COURSE_ID, STUDENT_ID))
        .isInstanceOfSatisfying(
            ConflictException.class, ex -> assertThat(ex.getCode()).isEqualTo("ALREADY_ENROLLED"));
    verify(enrollmentRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("успешная запись сохраняет её и публикует StudentEnrolledEvent один раз")
  void enrollStudent_success_publishesEventOnce() {
    // arrange
    when(userRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student()));
    when(enrollmentRepository.existsByStudentIdAndCourseId(STUDENT_ID, COURSE_ID))
        .thenReturn(false);
    when(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .thenAnswer(invocation -> withId(invocation.getArgument(0, Enrollment.class), 99L));

    // act
    service.enrollStudent(COURSE_ID, STUDENT_ID);

    // assert
    ArgumentCaptor<StudentEnrolledEvent> event =
        ArgumentCaptor.forClass(StudentEnrolledEvent.class);
    verify(eventPublisher).publishEvent(event.capture());
    assertThat(event.getValue())
        .isEqualTo(new StudentEnrolledEvent(99L, STUDENT_ID, COURSE_ID, "Java"));
  }

  @Test
  @DisplayName("администратор без studentId получает 400 STUDENT_ID_REQUIRED")
  void enrollStudent_adminWithoutStudentId_throwsStudentIdRequired() {
    // arrange
    when(currentUser.isAdmin()).thenReturn(true);

    // act + assert
    assertThatThrownBy(() -> service.enrollStudent(COURSE_ID, null))
        .isInstanceOfSatisfying(
            BusinessRuleException.class,
            ex -> assertThat(ex.getCode()).isEqualTo("STUDENT_ID_REQUIRED"));
    verify(enrollmentRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("студент без studentId записывает самого себя по id из токена")
  void enrollStudent_studentWithoutStudentId_enrollsCurrentUser() {
    // arrange
    when(currentUser.isAdmin()).thenReturn(false);
    when(currentUser.id()).thenReturn(STUDENT_ID);
    when(userRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student()));
    when(enrollmentRepository.existsByStudentIdAndCourseId(STUDENT_ID, COURSE_ID))
        .thenReturn(false);
    when(enrollmentRepository.saveAndFlush(any(Enrollment.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));

    // act
    service.enrollStudent(COURSE_ID, null);

    // assert
    verify(accessPolicy).requireSelfOrAdmin(STUDENT_ID);
    verify(enrollmentRepository).saveAndFlush(any(Enrollment.class));
  }

  private static User student() {
    return withId(new User("Student", "s@example.com", "hash", Role.STUDENT), STUDENT_ID);
  }

  private static <T> T withId(T entity, long id) {
    ReflectionTestUtils.setField(entity, "id", id);
    return entity;
  }
}
