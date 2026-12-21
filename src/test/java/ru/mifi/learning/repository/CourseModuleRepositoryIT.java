package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.QuestionType;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.support.EntityFixtures;
import ru.mifi.learning.support.PostgresContainer;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class CourseModuleRepositoryIT implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired JdbcTemplate jdbc;
  @Autowired CourseModuleRepository courseModuleRepository;
  @Autowired CourseRepository courseRepository;
  @Autowired QuizRepository quizRepository;

  EntityFixtures fixtures;

  @BeforeEach
  void setUp() {
    fixtures = new EntityFixtures(entityManager);
  }

  private long count(String table) {
    return jdbc.queryForObject("select count(*) from " + table, Long.class);
  }

  @Test
  @DisplayName("сохранение модуля с тестом каскадом сохраняет вопросы и варианты")
  void save_moduleWithQuiz_cascadesQuestionsAndOptions() {
    // act
    CourseModule module = fixtures.moduleWithQuiz();

    // assert
    assertThat(module.getQuiz().getId()).isNotNull();
    assertThat(count("quizzes")).isEqualTo(1);
    assertThat(count("questions")).isEqualTo(2);
    assertThat(count("answer_options")).isEqualTo(4);
  }

  @Test
  @DisplayName("удаление модуля из курса удаляет тест, вопросы и варианты каскадом")
  void removeModule_withQuiz_cascadesQuizQuestionsOptions() {
    // arrange
    CourseModule module = fixtures.moduleWithQuiz();
    Course course = module.getCourse();

    // act
    course.removeModule(module);
    entityManager.flush();

    // assert
    assertThat(count("modules")).isZero();
    assertThat(count("lessons")).isZero();
    assertThat(count("quizzes")).isZero();
    assertThat(count("questions")).isZero();
    assertThat(count("answer_options")).isZero();
  }

  @Test
  @DisplayName("снятие теста с модуля удаляет тест через orphanRemoval, модуль остаётся")
  void setQuizNull_orphanRemoval_deletesQuizOnly() {
    // arrange
    CourseModule module = fixtures.moduleWithQuiz();

    // act
    module.setQuiz(null);
    entityManager.flush();

    // assert
    assertThat(count("modules")).isEqualTo(1);
    assertThat(count("quizzes")).isZero();
    assertThat(count("answer_options")).isZero();
  }

  @Test
  @DisplayName("тест ищется по модулю запросом, обратного поля в Quiz нет")
  void findByQuizId_returnsOwningModule() {
    // arrange
    CourseModule module = fixtures.moduleWithQuiz();
    Long quizId = module.getQuiz().getId();
    entityManager.clear();

    // act
    CourseModule found = courseModuleRepository.findByQuizId(quizId).orElseThrow();

    // assert
    assertThat(found.getId()).isEqualTo(module.getId());
  }

  @Test
  @DisplayName("вопросы и варианты возвращаются по position независимо от порядка вставки")
  void findWithQuestions_orderedByPosition() {
    // arrange
    Quiz quiz = new Quiz("Ordered");
    Question late = new Question("late", QuestionType.SINGLE_CHOICE, 1, 5);
    Question early = new Question("early", QuestionType.MULTIPLE_CHOICE, 1, 1);
    early.addOption(new AnswerOption("b", false, 2));
    early.addOption(new AnswerOption("a", true, 1));
    quiz.addQuestion(late);
    quiz.addQuestion(early);
    CourseModule module = fixtures.moduleWithQuiz();
    module.setQuiz(quiz);
    entityManager.flush();
    entityManager.clear();

    // act
    Quiz found = quizRepository.findWithQuestionsById(quiz.getId()).orElseThrow();

    // assert
    assertThat(found.getQuestions()).extracting(Question::getText).containsExactly("early", "late");
  }

  @Test
  @DisplayName("один тест у двух модулей нарушает уникальность quiz_id")
  void save_sameQuizInTwoModules_throwsDataIntegrityViolation() {
    // arrange
    CourseModule first = fixtures.moduleWithQuiz();
    CourseModule second = new CourseModule("Second", 1);
    first.getCourse().addModule(second);
    second.setQuiz(first.getQuiz());

    // act + assert
    assertThatThrownBy(() -> courseModuleRepository.saveAndFlush(second))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(
            ex ->
                assertThat(ConstraintErrorCodes.codeFor(ex))
                    .isEqualTo(ConstraintErrorCodes.UNKNOWN));
  }
}
