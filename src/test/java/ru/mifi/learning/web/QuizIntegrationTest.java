package ru.mifi.learning.web;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.CourseModuleRepository;
import ru.mifi.learning.repository.QuestionRepository;
import ru.mifi.learning.repository.QuizRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.support.TestData;

/**
 * Общие данные для {@code QuizControllerIT} и {@code QuizFlowIT}: курс преподавателя {@code
 * teacher} из двух модулей, у первого тест из двух вопросов по два варианта (первый верный), на
 * курс записан {@code student}, {@code outsider} не записан никуда.
 */
abstract class QuizIntegrationTest extends CourseContentIntegrationTest {

  @Autowired protected CourseModuleRepository moduleRepository;
  @Autowired protected QuizRepository quizRepository;
  @Autowired protected QuestionRepository questionRepository;
  @Autowired protected QuizSubmissionRepository quizSubmissionRepository;

  protected Course course;
  protected User outsider;
  protected Long moduleWithQuizId;
  protected Long moduleWithoutQuizId;
  protected Long quizId;
  protected List<Question> questions;

  @BeforeEach
  void setUpQuiz() {
    course = courseRepository.save(TestData.courseWithStructure(category, teacher, 2, 1));
    enroll(student, course);
    outsider = saveUser(Role.STUDENT);
    List<CourseModule> modules =
        moduleRepository.findByCourseIdOrderByOrderIndexAscIdAsc(course.getId());
    moduleWithQuizId = modules.get(0).getId();
    moduleWithoutQuizId = modules.get(1).getId();
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status ->
                moduleRepository
                    .findById(moduleWithQuizId)
                    .orElseThrow()
                    .setQuiz(TestData.quizWithQuestions()));
    quizId =
        moduleRepository
            .findWithCourseAndQuizById(moduleWithQuizId)
            .orElseThrow()
            .getQuiz()
            .getId();
    questions = questionRepository.findByQuizIdOrderByPositionAscIdAsc(quizId);
  }

  protected Long correctOptionId(int questionIndex) {
    return questions.get(questionIndex).getOptions().stream()
        .filter(AnswerOption::isCorrect)
        .findFirst()
        .orElseThrow()
        .getId();
  }

  protected Long wrongOptionId(int questionIndex) {
    return questions.get(questionIndex).getOptions().stream()
        .filter(option -> !option.isCorrect())
        .findFirst()
        .orElseThrow()
        .getId();
  }

  /** Тело {@code TakeQuizRequest}: {@code {"answers":{"<вопрос>":[<варианты>]}}}. */
  protected static String answersBody(Map<Long, List<Long>> answers) {
    String entries =
        answers.entrySet().stream()
            .map(
                entry ->
                    "\"" + entry.getKey() + "\":" + entry.getValue().toString().replace(" ", ""))
            .collect(Collectors.joining(","));
    return "{\"answers\":{" + entries + "}}";
  }

  /** Все ответы верные: {@code answersBody} по обоим вопросам. */
  protected String allCorrectBody() {
    return answersBody(
        Map.of(
            questions.get(0).getId(), List.of(correctOptionId(0)),
            questions.get(1).getId(), List.of(correctOptionId(1))));
  }

  protected String allWrongBody() {
    return answersBody(
        Map.of(
            questions.get(0).getId(), List.of(wrongOptionId(0)),
            questions.get(1).getId(), List.of(wrongOptionId(1))));
  }

  /** Попытка, сохранённая мимо API: нужна, чтобы проверить блокировку правок теста. */
  protected void saveAttempt(User author) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status ->
                quizSubmissionRepository.save(
                    new QuizSubmission(
                        quizRepository.getReferenceById(quizId),
                        author,
                        1,
                        0,
                        2,
                        0,
                        false,
                        Instant.parse("2026-11-05T10:00:00Z"))));
  }

  protected void setMaxAttempts(Integer maxAttempts) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status -> quizRepository.findById(quizId).orElseThrow().setMaxAttempts(maxAttempts));
  }
}
