package ru.mifi.learning.service.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mifi.learning.dto.ProgressResponse;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.LessonProgress;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.ForbiddenActionException;
import ru.mifi.learning.mapper.CertificateMapper;
import ru.mifi.learning.repository.CertificateRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.LessonProgressRepository;
import ru.mifi.learning.repository.LessonRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.impl.ProgressServiceImpl;

@ExtendWith(MockitoExtension.class)
class ProgressServiceImplTest {

  private static final long ENROLLMENT_ID = 5L;
  private static final long COURSE_ID = 10L;
  private static final long STUDENT_ID = 7L;
  private static final long LESSON_ID = 3L;

  @Mock EnrollmentRepository enrollmentRepository;
  @Mock LessonRepository lessonRepository;
  @Mock LessonProgressRepository progressRepository;
  @Mock CertificateRepository certificateRepository;
  @Mock QuizSubmissionRepository quizSubmissionRepository;
  @Mock UserRepository userRepository;
  @Mock CertificateMapper certificateMapper;
  @Mock AccessPolicy accessPolicy;
  @Mock CurrentUser currentUser;
  @Mock ApplicationEventPublisher eventPublisher;

  @InjectMocks ProgressServiceImpl service;

  Enrollment enrollment;

  @BeforeEach
  void setUp() {
    User teacher = withId(new User("Teacher", "t@example.com", "hash", Role.TEACHER), 1L);
    User student = withId(new User("Student", "s@example.com", "hash", Role.STUDENT), STUDENT_ID);
    Course course = withId(new Course("Java", null, teacher), COURSE_ID);
    enrollment =
        withId(
            new Enrollment(student, course, Instant.parse("2026-11-01T10:00:00Z")), ENROLLMENT_ID);
  }

  @Test
  @DisplayName("сертификат при неполном прогрессе отклоняется с 409 COURSE_NOT_FINISHED")
  void issueCertificate_progressIncomplete_throwsCourseNotFinished() {
    // arrange
    when(enrollmentRepository.findWithCourseById(ENROLLMENT_ID))
        .thenReturn(Optional.of(enrollment));
    when(progressRepository.countByEnrollmentId(ENROLLMENT_ID)).thenReturn(1L);
    when(progressRepository.countLessonsOfCourse(COURSE_ID)).thenReturn(3L);

    // act + assert
    assertThatThrownBy(() -> service.issueCertificate(ENROLLMENT_ID))
        .isInstanceOfSatisfying(
            ConflictException.class,
            ex -> assertThat(ex.getCode()).isEqualTo("COURSE_NOT_FINISHED"));
    verify(certificateRepository, never()).saveAndFlush(any());
    verify(eventPublisher, never()).publishEvent(any(Object.class));
  }

  @Test
  @DisplayName("сертификат по уже завершённой записи отклоняется с 409 ALREADY_COMPLETED")
  void issueCertificate_alreadyCompleted_throwsAlreadyCompleted() {
    // arrange
    enrollment.complete(Instant.parse("2026-11-05T10:00:00Z"));
    when(enrollmentRepository.findWithCourseById(ENROLLMENT_ID))
        .thenReturn(Optional.of(enrollment));

    // act + assert
    assertThatThrownBy(() -> service.issueCertificate(ENROLLMENT_ID))
        .isInstanceOfSatisfying(
            ConflictException.class, ex -> assertThat(ex.getCode()).isEqualTo("ALREADY_COMPLETED"));
    verify(certificateRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("повторное завершение урока не пишет прогресс второй раз")
  void completeLesson_alreadyDone_doesNotSaveAgain() {
    // arrange
    stubLessonOfCourse();
    when(progressRepository.existsByEnrollmentIdAndLessonId(ENROLLMENT_ID, LESSON_ID))
        .thenReturn(true);
    stubCounts(1L, 2L);

    // act
    ProgressResponse response = service.completeLesson(ENROLLMENT_ID, LESSON_ID);

    // assert
    verify(progressRepository, never()).saveAndFlush(any());
    assertThat(response.completedLessons()).isEqualTo(1L);
    assertThat(response.totalLessons()).isEqualTo(2L);
  }

  @Test
  @DisplayName("первое завершение урока сохраняет прогресс один раз")
  void completeLesson_firstTime_savesProgressOnce() {
    // arrange
    stubLessonOfCourse();
    when(progressRepository.existsByEnrollmentIdAndLessonId(ENROLLMENT_ID, LESSON_ID))
        .thenReturn(false);
    stubCounts(1L, 2L);

    // act
    service.completeLesson(ENROLLMENT_ID, LESSON_ID);

    // assert
    verify(progressRepository).saveAndFlush(any(LessonProgress.class));
  }

  @Test
  @DisplayName("чужая запись не позволяет отметить урок: 403 NOT_ENROLLED")
  void completeLesson_enrollmentOfAnotherStudent_throwsNotEnrolled() {
    // arrange
    when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));
    when(currentUser.id()).thenReturn(STUDENT_ID + 1);

    // act + assert
    assertThatThrownBy(() -> service.completeLesson(ENROLLMENT_ID, LESSON_ID))
        .isInstanceOfSatisfying(
            ForbiddenActionException.class,
            ex -> assertThat(ex.getCode()).isEqualTo("NOT_ENROLLED"));
    verify(progressRepository, never()).saveAndFlush(any());
  }

  private void stubLessonOfCourse() {
    when(enrollmentRepository.findById(ENROLLMENT_ID)).thenReturn(Optional.of(enrollment));
    when(currentUser.id()).thenReturn(STUDENT_ID);
    when(lessonRepository.findById(LESSON_ID))
        .thenReturn(Optional.of(withId(new Lesson("Урок", 0), LESSON_ID)));
    when(progressRepository.lessonBelongsToCourse(LESSON_ID, COURSE_ID)).thenReturn(true);
  }

  private void stubCounts(long completed, long total) {
    when(progressRepository.countByEnrollmentId(ENROLLMENT_ID)).thenReturn(completed);
    when(progressRepository.countLessonsOfCourse(COURSE_ID)).thenReturn(total);
  }

  private static <T> T withId(T entity, long id) {
    ReflectionTestUtils.setField(entity, "id", id);
    return entity;
  }
}
