package ru.mifi.learning.service.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import ru.mifi.learning.dto.ReviewRequest;
import ru.mifi.learning.dto.ReviewResponse;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.ForbiddenActionException;
import ru.mifi.learning.mapper.ReviewMapper;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.impl.ReviewServiceImpl;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

  private static final long COURSE_ID = 10L;
  private static final long STUDENT_ID = 7L;
  private static final long REVIEW_ID = 4L;

  @Mock CourseReviewRepository reviewRepository;
  @Mock CourseRepository courseRepository;
  @Mock UserRepository userRepository;
  @Mock AccessPolicy accessPolicy;
  @Mock CurrentUser currentUser;
  @Mock ReviewMapper mapper;

  @InjectMocks ReviewServiceImpl service;

  Course course;
  User student;

  @BeforeEach
  void setUp() {
    User teacher = withId(new User("Teacher", "t@example.com", "hash", Role.TEACHER), 1L);
    student = withId(new User("Student", "s@example.com", "hash", Role.STUDENT), STUDENT_ID);
    course = withId(new Course("Java", null, teacher), COURSE_ID);
  }

  @Test
  @DisplayName("второй отзыв студента на курс отклоняется с 409 ALREADY_REVIEWED")
  void create_reviewExists_throwsAlreadyReviewed() {
    // arrange
    when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
    when(currentUser.id()).thenReturn(STUDENT_ID);
    when(reviewRepository.existsByCourseIdAndStudentId(COURSE_ID, STUDENT_ID)).thenReturn(true);

    // act + assert
    assertThatThrownBy(() -> service.create(COURSE_ID, new ReviewRequest(5, "отлично")))
        .isInstanceOfSatisfying(
            ConflictException.class, ex -> assertThat(ex.getCode()).isEqualTo("ALREADY_REVIEWED"));
    verify(reviewRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("отзыв от студента, не записанного на курс, не сохраняется")
  void create_notEnrolled_doesNotSave() {
    // arrange
    when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
    doThrow(new ForbiddenActionException("NOT_ENROLLED", "не записан"))
        .when(accessPolicy)
        .requireEnrolled(course);

    // act + assert
    assertThatThrownBy(() -> service.create(COURSE_ID, new ReviewRequest(5, "отлично")))
        .isInstanceOf(ForbiddenActionException.class);
    verify(reviewRepository, never()).saveAndFlush(any());
  }

  @Test
  @DisplayName("первый отзыв сохраняется один раз с оценкой и текстом из запроса")
  void create_firstReview_savesOnce() {
    // arrange
    when(courseRepository.findById(COURSE_ID)).thenReturn(Optional.of(course));
    when(currentUser.id()).thenReturn(STUDENT_ID);
    when(reviewRepository.existsByCourseIdAndStudentId(COURSE_ID, STUDENT_ID)).thenReturn(false);
    when(userRepository.findById(STUDENT_ID)).thenReturn(Optional.of(student));
    when(reviewRepository.saveAndFlush(any(CourseReview.class)))
        .thenAnswer(invocation -> invocation.getArgument(0));
    ReviewResponse expected =
        new ReviewResponse(1L, COURSE_ID, null, 4, "хорошо", Instant.parse("2026-11-01T10:00:00Z"));
    when(mapper.toResponse(any(CourseReview.class))).thenReturn(expected);

    // act
    ReviewResponse actual = service.create(COURSE_ID, new ReviewRequest(4, "хорошо"));

    // assert
    assertThat(actual).isSameAs(expected);
    ArgumentCaptor<CourseReview> saved = ArgumentCaptor.forClass(CourseReview.class);
    verify(reviewRepository).saveAndFlush(saved.capture());
    assertThat(saved.getValue().getRating()).isEqualTo(4);
    assertThat(saved.getValue().getComment()).isEqualTo("хорошо");
    assertThat(saved.getValue().getStudent()).isSameAs(student);
    assertThat(saved.getValue().getCourse()).isSameAs(course);
  }

  @Test
  @DisplayName("удаление чужого отзыва прерывается исключением accessPolicy")
  void delete_foreignReview_throwsFromAccessPolicy() {
    // arrange
    User author = withId(new User("Author", "a@example.com", "hash", Role.STUDENT), 9L);
    CourseReview review = withId(new CourseReview(course, author, 3, "нормально"), REVIEW_ID);
    when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));
    doThrow(new AccessDeniedException("чужой отзыв")).when(accessPolicy).requireSelfOrAdmin(9L);

    // act + assert
    assertThatThrownBy(() -> service.delete(REVIEW_ID)).isInstanceOf(AccessDeniedException.class);
    verify(reviewRepository, never()).delete(any());
  }

  @Test
  @DisplayName("удаление своего отзыва вызывает delete репозитория")
  void delete_ownReview_deletesReview() {
    // arrange
    CourseReview review = withId(new CourseReview(course, student, 3, "нормально"), REVIEW_ID);
    when(reviewRepository.findById(REVIEW_ID)).thenReturn(Optional.of(review));

    // act
    service.delete(REVIEW_ID);

    // assert
    verify(accessPolicy).requireSelfOrAdmin(STUDENT_ID);
    verify(reviewRepository).delete(review);
  }

  private static <T> T withId(T entity, long id) {
    ReflectionTestUtils.setField(entity, "id", id);
    return entity;
  }
}
