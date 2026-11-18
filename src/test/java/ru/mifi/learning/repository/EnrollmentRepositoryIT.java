package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.hibernate.Hibernate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.Certificate;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.LessonProgress;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.support.EntityFixtures;
import ru.mifi.learning.support.PostgresContainer;
import ru.mifi.learning.support.TestData;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class EnrollmentRepositoryIT implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired JdbcTemplate jdbc;
  @Autowired EnrollmentRepository enrollmentRepository;
  @Autowired CertificateRepository certificateRepository;

  EntityFixtures fixtures;

  @BeforeEach
  void setUp() {
    fixtures = new EntityFixtures(entityManager);
  }

  @Test
  @DisplayName("запись сохраняется со статусом ACTIVE и находится по паре студент-курс")
  void save_enrollment_activeAndFoundByStudentAndCourse() {
    // arrange
    User student = fixtures.student();
    Course course = fixtures.course(1, 1);

    // act
    enrollmentRepository.saveAndFlush(TestData.enrollment(student, course));

    // assert
    assertThat(enrollmentRepository.existsByStudentIdAndCourseId(student.getId(), course.getId()))
        .isTrue();
    assertThat(enrollmentRepository.existsByStudentIdAndCourseId(student.getId(), -1L)).isFalse();
    assertThat(enrollmentRepository.findByStudentIdAndCourseId(student.getId(), course.getId()))
        .get()
        .extracting(Enrollment::getStatus)
        .isEqualTo(EnrollmentStatus.ACTIVE);
  }

  @Test
  @DisplayName(
      "повторная запись студента на курс нарушает uk_enrollment_student_course и даёт ALREADY_ENROLLED")
  void save_duplicateEnrollment_throwsAndMapsToAlreadyEnrolled() {
    // arrange
    User student = fixtures.student();
    Course course = fixtures.course(0, 0);
    enrollmentRepository.saveAndFlush(TestData.enrollment(student, course));

    // act + assert
    assertThatThrownBy(
            () -> enrollmentRepository.saveAndFlush(TestData.enrollment(student, course)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            ex -> assertThat(ConstraintErrorCodes.codeFor(ex)).isEqualTo("ALREADY_ENROLLED"));
  }

  @Test
  @DisplayName("студенты курса и курсы студента читаются страницей с загруженной связью")
  void findByCourseIdAndFindByStudentId_loadRelatedEntity() {
    // arrange
    User student = fixtures.student();
    Course course = fixtures.course(0, 0);
    enrollmentRepository.saveAndFlush(TestData.enrollment(student, course));
    entityManager.clear();

    // act
    Page<Enrollment> students =
        enrollmentRepository.findByCourseId(course.getId(), PageRequest.of(0, 10));
    Page<Enrollment> courses =
        enrollmentRepository.findByStudentId(student.getId(), PageRequest.of(0, 10));

    // assert
    assertThat(students.getContent()).hasSize(1);
    assertThat(Hibernate.isInitialized(students.getContent().get(0).getStudent())).isTrue();
    assertThat(courses.getContent()).hasSize(1);
    assertThat(Hibernate.isInitialized(courses.getContent().get(0).getCourse())).isTrue();
  }

  @Test
  @DisplayName("отписка удаляет прогресс уроков на стороне БД (ON DELETE CASCADE)")
  void delete_enrollment_removesLessonProgressByDatabaseCascade() {
    // arrange
    Course course = fixtures.course(1, 2);
    Enrollment enrollment =
        enrollmentRepository.saveAndFlush(TestData.enrollment(fixtures.student(), course));
    for (Lesson lesson : course.getModules().get(0).getLessons()) {
      entityManager.persist(new LessonProgress(enrollment, lesson, Instant.now()));
    }
    entityManager.flush();
    entityManager.clear();
    assertThat(jdbc.queryForObject("select count(*) from lesson_progress", Long.class))
        .isEqualTo(2);

    // act
    enrollmentRepository.deleteById(enrollment.getId());
    enrollmentRepository.flush();

    // assert
    assertThat(jdbc.queryForObject("select count(*) from lesson_progress", Long.class)).isZero();
    assertThat(jdbc.queryForObject("select count(*) from lessons", Long.class)).isEqualTo(2);
  }

  @Test
  @DisplayName(
      "второй сертификат на ту же запись нарушает уникальность enrollment_id (общий код: дубль отсекает сервис)")
  void save_secondCertificateForEnrollment_throwsDataIntegrityViolation() {
    // arrange
    Enrollment enrollment =
        enrollmentRepository.saveAndFlush(
            TestData.enrollment(fixtures.student(), fixtures.course(0, 0)));
    enrollment.complete(Instant.now());
    certificateRepository.saveAndFlush(
        new Certificate(enrollment, TestData.certificateCode(), Instant.now(), 90));

    // act + assert
    assertThatThrownBy(
            () ->
                certificateRepository.saveAndFlush(
                    new Certificate(enrollment, TestData.certificateCode(), Instant.now(), 80)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            ex ->
                assertThat(ConstraintErrorCodes.codeFor(ex))
                    .isEqualTo(ConstraintErrorCodes.UNKNOWN));
  }
}
