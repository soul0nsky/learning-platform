package ru.mifi.learning.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.QuestionRequest;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.QuestionUpdateRequest;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.QuizMapper;
import ru.mifi.learning.repository.QuestionRepository;
import ru.mifi.learning.service.QuestionService;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuestionServiceImpl implements QuestionService {

  private static final int DEFAULT_POINTS = 1;

  private final QuestionRepository questionRepository;
  private final QuizAccess access;
  private final QuizMapper mapper;

  @Override
  @Transactional
  public QuestionResponse addQuestion(Long quizId, QuestionRequest request) {
    CourseModule module = access.moduleOfQuizForAuthor(quizId);
    access.requireUnlocked(quizId);
    QuestionAssembler.requireValidShape(
        request.type(), QuestionAssembler.countCorrect(request.options()));
    Quiz quiz = module.getQuiz();
    int position = request.position() != null ? request.position() : nextPosition(quiz);
    int points = request.points() != null ? request.points() : DEFAULT_POINTS;
    Question question = new Question(request.text().trim(), request.type(), points, position);
    QuestionAssembler.fillOptions(question, request.options());
    quiz.addQuestion(question);
    questionRepository.save(question);
    log.info("question created id={} quiz={}", question.getId(), quizId);
    return mapper.toResponse(question);
  }

  @Override
  @Transactional
  public QuestionResponse updateQuestion(Long questionId, QuestionUpdateRequest request) {
    Question question = findForAuthor(questionId);
    access.requireUnlocked(question.getQuiz().getId());
    if (request.text() != null) {
      question.setText(request.text().trim());
    }
    if (request.points() != null) {
      question.setPoints(request.points());
    }
    if (request.position() != null) {
      question.setPosition(request.position());
    }
    if (request.type() != null) {
      question.setType(request.type());
    }
    if (request.options() != null) {
      question.getOptions().clear();
      QuestionAssembler.fillOptions(question, request.options());
    }
    // Тип или варианты могли измениться по отдельности: проверяется итоговое состояние вопроса.
    QuestionAssembler.requireValidShape(
        question.getType(), question.getOptions().stream().filter(AnswerOption::isCorrect).count());
    log.info("question updated id={}", questionId);
    return mapper.toResponse(question);
  }

  @Override
  @Transactional
  public void deleteQuestion(Long questionId) {
    Question question = findForAuthor(questionId);
    access.requireUnlocked(question.getQuiz().getId());
    questionRepository.delete(question);
    log.info("question deleted id={}", questionId);
  }

  /** Вопрос, права на который проверены через модуль его теста. */
  private Question findForAuthor(Long questionId) {
    Question question =
        questionRepository
            .findWithQuizAndOptionsById(questionId)
            .orElseThrow(() -> new NotFoundException("Question", questionId));
    access.moduleOfQuizForAuthor(question.getQuiz().getId());
    return question;
  }

  private int nextPosition(Quiz quiz) {
    return quiz.getQuestions().stream().mapToInt(Question::getPosition).max().orElse(-1) + 1;
  }

  @Override
  @Transactional(readOnly = true)
  public QuestionResponse getQuestion(Long questionId) {
    return mapper.toResponse(findForAuthor(questionId));
  }
}
