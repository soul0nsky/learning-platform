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
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.SubmissionStatus;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.support.EntityFixtures;
import ru.mifi.learning.support.PostgresContainer;
import ru.mifi.learning.support.TestData;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class SubmissionRepositoryTest implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired SubmissionRepository submissionRepository;

  EntityFixtures fixtures;
  Course course;
  Assignment assignment;
  User student;

  @BeforeEach
  void setUp() {
    fixtures = new EntityFixtures(entityManager);
    course = fixtures.course(1, 1);
    assignment = course.getModules().get(0).getLessons().get(0).getAssignments().get(0);
    student = fixtures.student();
  }

  @Test
  @DisplayName(
      "повторное решение того же задания нарушает uk_submission_assignment_student и даёт ALREADY_SUBMITTED")
  void save_duplicateSubmission_throwsAndMapsToAlreadySubmitted() {
    // arrange
    submissionRepository.saveAndFlush(TestData.submission(assignment, student));

    // act + assert
    assertThatThrownBy(
            () -> submissionRepository.saveAndFlush(TestData.submission(assignment, student)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            ex -> assertThat(ConstraintErrorCodes.codeFor(ex)).isEqualTo("ALREADY_SUBMITTED"));
  }

  @Test
  @DisplayName("оценка переводит решение в GRADED и сохраняет балл")
  void grade_submission_persistsScoreAndStatus() {
    // arrange
    Submission submission =
        submissionRepository.saveAndFlush(TestData.submission(assignment, student));

    // act
    submission.grade(85, "Хорошо", Instant.now());
    submissionRepository.saveAndFlush(submission);
    entityManager.clear();
    Submission found = submissionRepository.findById(submission.getId()).orElseThrow();

    // assert
    assertThat(found.getStatus()).isEqualTo(SubmissionStatus.GRADED);
    assertThat(found.getScore()).isEqualTo(85);
    assertThat(found.getFeedback()).isEqualTo("Хорошо");
  }

  @Test
  @DisplayName("решения задания читаются страницей с загруженным студентом")
  void findByAssignmentId_loadsStudent() {
    // arrange
    submissionRepository.saveAndFlush(TestData.submission(assignment, student));
    entityManager.clear();

    // act
    var page = submissionRepository.findByAssignmentId(assignment.getId(), PageRequest.of(0, 10));
    var mine = submissionRepository.findByStudentId(student.getId(), PageRequest.of(0, 10));

    // assert
    assertThat(page.getContent()).hasSize(1);
    assertThat(Hibernate.isInitialized(page.getContent().get(0).getStudent())).isTrue();
    assertThat(Hibernate.isInitialized(mine.getContent().get(0).getAssignment())).isTrue();
  }

  @Test
  @DisplayName("exists-проверки находят решения на уровне задания, урока, модуля и курса")
  void existsBy_assignmentLevels_findSubmissions() {
    // arrange
    submissionRepository.saveAndFlush(TestData.submission(assignment, student));
    Long lessonId = assignment.getLesson().getId();
    Long moduleId = assignment.getLesson().getModule().getId();

    // act + assert
    assertThat(submissionRepository.existsByAssignmentId(assignment.getId())).isTrue();
    assertThat(submissionRepository.existsByAssignmentLessonId(lessonId)).isTrue();
    assertThat(submissionRepository.existsByAssignmentLessonModuleId(moduleId)).isTrue();
    assertThat(submissionRepository.existsByAssignmentLessonModuleCourseId(course.getId()))
        .isTrue();
    assertThat(submissionRepository.existsByStudentId(student.getId())).isTrue();
    assertThat(submissionRepository.existsByAssignmentLessonModuleCourseId(-1L)).isFalse();
  }
}
