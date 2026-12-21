package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.QuizResultResponse;
import ru.mifi.learning.dto.QuizSubmissionResponse;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.QuizPassedEvent;
import ru.mifi.learning.exception.BusinessRuleException;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.mapper.QuizMapper;
import ru.mifi.learning.repository.QuestionRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.QuizAttemptService;
import ru.mifi.learning.service.impl.QuizScoringService.Score;
import ru.mifi.learning.service.impl.QuizScoringService.ScoredQuestion;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuizAttemptServiceImpl implements QuizAttemptService {

  private final QuizSubmissionRepository submissionRepository;
  private final QuestionRepository questionRepository;
  private final UserRepository userRepository;
  private final QuizAccess access;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;
  private final QuizScoringService scoring;
  private final QuizMapper mapper;
  private final ApplicationEventPublisher events;

  @Override
  @Transactional
  public QuizResultResponse takeQuiz(Long quizId, Map<Long, Set<Long>> answers) {
    CourseModule module = access.moduleOfQuiz(quizId);
    accessPolicy.requireEnrolled(module.getCourse());
    Quiz quiz = module.getQuiz();
    Long studentId = currentUser.id();
    int attemptNo = nextAttemptNo(quiz, studentId);
    List<Question> questions = loadQuestions(quizId);
    Set<AnswerOption> selected = resolveSelected(questions, answers);
    Score score = scoring.score(questions.stream().map(this::toScored).toList(), answers);
    QuizSubmission submission = newSubmission(quiz, studentId, attemptNo, score, selected);
    // saveAndFlush сразу отправляет INSERT: дубль из гонки падает на ограничении в этом методе.
    submissionRepository.saveAndFlush(submission);
    announceResult(submission, quizId, studentId);
    return mapper.toResult(submission);
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<QuizSubmissionResponse> submissionsOfQuiz(Long quizId, Pageable pageable) {
    access.moduleOfQuizForAuthor(quizId);
    return PageResponse.of(
        submissionRepository.findByQuizId(quizId, pageable).map(mapper::toResponse));
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<QuizSubmissionResponse> submissionsOfStudent(
      Long studentId, Pageable pageable) {
    accessPolicy.requireSelfOrAdmin(studentId);
    findOrThrow(userRepository, studentId, "User");
    return PageResponse.of(
        submissionRepository.findByStudentId(studentId, pageable).map(mapper::toResponse));
  }

  private List<Question> loadQuestions(Long quizId) {
    List<Question> questions = questionRepository.findByQuizIdOrderByPositionAscIdAsc(quizId);
    if (questions.isEmpty()) {
      throw new ConflictException("QUIZ_EMPTY", "В тесте " + quizId + " нет вопросов");
    }
    return questions;
  }

  private QuizSubmission newSubmission(
      Quiz quiz, Long studentId, int attemptNo, Score score, Set<AnswerOption> selected) {
    User student = findOrThrow(userRepository, studentId, "User");
    QuizSubmission submission =
        new QuizSubmission(
            quiz,
            student,
            attemptNo,
            score.score(),
            score.maxScore(),
            score.percent(),
            score.percent() >= quiz.getPassingScorePercent(),
            Instant.now());
    submission.getSelectedOptions().addAll(selected);
    return submission;
  }

  private void announceResult(QuizSubmission submission, Long quizId, Long studentId) {
    log.info(
        "quiz taken submission={} quiz={} student={} attempt={} percent={} passed={}",
        submission.getId(),
        quizId,
        studentId,
        submission.getAttemptNo(),
        submission.getPercent(),
        submission.isPassed());
    if (submission.isPassed()) {
      events.publishEvent(new QuizPassedEvent(submission.getId(), studentId, quizId));
    }
  }

  /** Номер новой попытки; лимит проверяется до подсчёта баллов, чтобы не считать зря. */
  private int nextAttemptNo(Quiz quiz, Long studentId) {
    long previous = submissionRepository.countByQuizIdAndStudentId(quiz.getId(), studentId);
    if (quiz.getMaxAttempts() != null && previous >= quiz.getMaxAttempts()) {
      throw new ConflictException(
          "ATTEMPTS_EXCEEDED",
          "Исчерпан лимит попыток теста " + quiz.getId() + ": " + quiz.getMaxAttempts());
    }
    return (int) previous + 1;
  }

  /**
   * Варианты, отмеченные студентом. Вопрос должен быть из этого теста, а вариант из того вопроса,
   * на который он отвечает: вариант соседнего вопроса или чужого теста даёт 400.
   */
  private Set<AnswerOption> resolveSelected(
      List<Question> questions, Map<Long, Set<Long>> answers) {
    Map<Long, Question> byId = new HashMap<>();
    questions.forEach(question -> byId.put(question.getId(), question));
    Set<AnswerOption> selected = new HashSet<>();
    answers.forEach(
        (questionId, optionIds) -> {
          Question question = byId.get(questionId);
          if (question == null) {
            throw invalidAnswer("вопрос " + questionId + " не относится к этому тесту");
          }
          if (optionIds == null) {
            return; // вопрос без выбранных вариантов: студент не отвечал
          }
          for (Long optionId : optionIds) {
            selected.add(optionOf(question, optionId));
          }
        });
    return selected;
  }

  private AnswerOption optionOf(Question question, Long optionId) {
    return question.getOptions().stream()
        .filter(option -> option.getId().equals(optionId))
        .findFirst()
        .orElseThrow(
            () ->
                invalidAnswer(
                    "вариант " + optionId + " не относится к вопросу " + question.getId()));
  }

  private ScoredQuestion toScored(Question question) {
    Set<Long> correctIds = new HashSet<>();
    question.getOptions().stream()
        .filter(AnswerOption::isCorrect)
        .forEach(option -> correctIds.add(option.getId()));
    return new ScoredQuestion(
        question.getId(), question.getType(), question.getPoints(), correctIds);
  }

  private BusinessRuleException invalidAnswer(String reason) {
    return new BusinessRuleException("INVALID_ANSWER", "Некорректный ответ: " + reason);
  }
}
