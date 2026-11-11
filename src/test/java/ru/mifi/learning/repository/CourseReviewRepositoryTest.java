package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.support.EntityFixtures;
import ru.mifi.learning.support.PostgresContainer;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class CourseReviewRepositoryTest implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired CourseReviewRepository courseReviewRepository;

  EntityFixtures fixtures;
  Course course;
  User student;

  @BeforeEach
  void setUp() {
    fixtures = new EntityFixtures(entityManager);
    course = fixtures.course(0, 0);
    student = fixtures.student();
  }

  @Test
  @DisplayName(
      "второй отзыв студента на курс нарушает uk_course_review_student_course и даёт ALREADY_REVIEWED")
  void save_duplicateReview_throwsAndMapsToAlreadyReviewed() {
    // arrange
    courseReviewRepository.saveAndFlush(new CourseReview(course, student, 5, "ok"));

    // act + assert
    assertThatThrownBy(
            () ->
                courseReviewRepository.saveAndFlush(new CourseReview(course, student, 4, "again")))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            ex -> assertThat(ConstraintErrorCodes.codeFor(ex)).isEqualTo("ALREADY_REVIEWED"));
  }

  @Test
  @DisplayName("оценка вне 1..5 отклоняется Bean Validation до обращения к базе")
  void save_ratingOutOfRange_rejectedByBeanValidation() {
    // act + assert
    assertThatThrownBy(
            () -> courseReviewRepository.saveAndFlush(new CourseReview(course, student, 6, "wow")))
        .isInstanceOf(ConstraintViolationException.class);
  }

  @Test
  @DisplayName("exists-проверки находят отзывы по курсу и студенту")
  void existsBy_courseAndStudent_findReview() {
    // arrange
    courseReviewRepository.saveAndFlush(new CourseReview(course, student, 3, null));

    // act + assert
    assertThat(courseReviewRepository.existsByCourseIdAndStudentId(course.getId(), student.getId()))
        .isTrue();
    assertThat(courseReviewRepository.existsByCourseId(course.getId())).isTrue();
    assertThat(courseReviewRepository.existsByStudentId(student.getId())).isTrue();
    assertThat(courseReviewRepository.existsByCourseId(-1L)).isFalse();
  }
}
