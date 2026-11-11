package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.support.EntityFixtures;
import ru.mifi.learning.support.PostgresContainer;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class QuizRepositoryTest implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired JdbcTemplate jdbc;
  @Autowired QuizSubmissionRepository quizSubmissionRepository;
  @Autowired QuestionRepository questionRepository;

  EntityFixtures fixtures;
  CourseModule module;
  Quiz quiz;
  User student;

  @BeforeEach
  void setUp() {
    fixtures = new EntityFixtures(entityManager);
    module = fixtures.moduleWithQuiz();
    quiz = module.getQuiz();
    student = fixtures.student();
  }

  private QuizSubmission attempt(int attemptNo) {
    return new QuizSubmission(quiz, student, attemptNo, 1, 2, 50, false, Instant.now());
  }

  @Test
  @DisplayName("попытка сохраняет выбранные варианты в таблице quiz_submission_answers")
  void save_attemptWithSelectedOptions_writesJoinTable() {
    // arrange
    QuizSubmission attempt = attempt(1);
    Question question = quiz.getQuestions().get(0);
    attempt.getSelectedOptions().addAll(question.getOptions());

    // act
    quizSubmissionRepository.saveAndFlush(attempt);
    entityManager.clear();

    // assert
    assertThat(jdbc.queryForObject("select count(*) from quiz_submission_answers", Long.class))
        .isEqualTo(2);
    assertThat(quizSubmissionRepository.countByQuizIdAndStudentId(quiz.getId(), student.getId()))
        .isEqualTo(1);
  }

  @Test
  @DisplayName("повтор номера попытки нарушает uk_quiz_submission_attempt и даёт ATTEMPT_CONFLICT")
  void save_duplicateAttemptNumber_throwsAndMapsToAttemptConflict() {
    // arrange
    quizSubmissionRepository.saveAndFlush(attempt(1));

    // act + assert
    assertThatThrownBy(() -> quizSubmissionRepository.saveAndFlush(attempt(1)))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            ex -> assertThat(ConstraintErrorCodes.codeFor(ex)).isEqualTo("ATTEMPT_CONFLICT"));
  }

  @Test
  @DisplayName("вопросы теста читаются вместе с вариантами одним запросом")
  void findByQuizId_loadsOptionsWithQuestions() {
    // arrange
    entityManager.clear();

    // act
    List<Question> questions = questionRepository.findByQuizIdOrderByPositionAscIdAsc(quiz.getId());
    entityManager.clear();

    // assert
    assertThat(questions).hasSize(2);
    assertThat(questions.get(0).getOptions())
        .extracting(AnswerOption::getText)
        .containsExactly("right", "wrong");
  }

  @Test
  @DisplayName("exists-проверки находят попытки по тесту, модулю и курсу")
  void existsBy_quizModuleCourse_findAttempts() {
    // arrange
    Long moduleId = module.getId();
    Long courseId = module.getCourse().getId();
    assertThat(quizSubmissionRepository.existsByModuleId(moduleId)).isFalse();
    quizSubmissionRepository.saveAndFlush(attempt(1));

    // act + assert
    assertThat(quizSubmissionRepository.existsByQuizId(quiz.getId())).isTrue();
    assertThat(quizSubmissionRepository.existsByModuleId(moduleId)).isTrue();
    assertThat(quizSubmissionRepository.existsByCourseId(courseId)).isTrue();
    assertThat(quizSubmissionRepository.existsByCourseId(-1L)).isFalse();
    assertThat(quizSubmissionRepository.existsByStudentId(student.getId())).isTrue();
  }
}
