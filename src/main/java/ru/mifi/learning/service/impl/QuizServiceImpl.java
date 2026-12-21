package ru.mifi.learning.service.impl;

import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.QuizContent;
import ru.mifi.learning.dto.QuizRequest;
import ru.mifi.learning.dto.QuizUpsertResult;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.QuizMapper;
import ru.mifi.learning.repository.CourseModuleRepository;
import ru.mifi.learning.repository.QuestionRepository;
import ru.mifi.learning.repository.QuizRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.service.QuizService;

@Slf4j
@Service
@RequiredArgsConstructor
public class QuizServiceImpl implements QuizService {

  private static final int DEFAULT_PASSING_SCORE = 60;

  private final CourseModuleRepository moduleRepository;
  private final QuizRepository quizRepository;
  private final QuestionRepository questionRepository;
  private final QuizAccess access;
  private final AccessPolicy accessPolicy;
  private final QuizMapper mapper;

  @Override
  @Transactional
  public QuizUpsertResult saveQuiz(Long moduleId, QuizRequest request) {
    CourseModule module = findModule(moduleId);
    accessPolicy.requireCourseTeacherOrAdmin(module.getCourse());
    boolean created = module.getQuiz() == null;
    Quiz quiz = created ? new Quiz(request.title().trim()) : module.getQuiz();
    int passingScore =
        request.passingScorePercent() != null
            ? request.passingScorePercent()
            : DEFAULT_PASSING_SCORE;
    if (!created && changesRules(quiz, request, passingScore)) {
      access.requireUnlocked(quiz.getId());
    }
    quiz.setTitle(request.title().trim());
    quiz.setTimeLimitMinutes(request.timeLimitMinutes());
    quiz.setPassingScorePercent(passingScore);
    quiz.setMaxAttempts(request.maxAttempts());
    if (created) {
      module.setQuiz(quiz);
      quizRepository.save(quiz);
    }
    List<Question> questions =
        created ? List.of() : questionRepository.findByQuizIdOrderByPositionAscIdAsc(quiz.getId());
    log.info("quiz {} id={} module={}", created ? "created" : "replaced", quiz.getId(), moduleId);
    return new QuizUpsertResult(mapper.toResponse(quiz, moduleId, questions), created);
  }

  @Override
  @Transactional
  public void deleteQuiz(Long moduleId) {
    CourseModule module = findModule(moduleId);
    accessPolicy.requireCourseTeacherOrAdmin(module.getCourse());
    Quiz quiz = module.getQuiz();
    if (quiz == null) {
      throw NotFoundException.withMessage("Quiz", "У модуля " + moduleId + " нет теста");
    }
    access.requireUnlocked(quiz.getId());
    // Связью владеет модуль, поэтому orphanRemoval удалит тест с вопросами и вариантами.
    module.setQuiz(null);
    log.info("quiz deleted id={} module={}", quiz.getId(), moduleId);
  }

  @Override
  @Transactional(readOnly = true)
  public QuizContent getQuiz(Long quizId) {
    CourseModule module = access.moduleOfQuiz(quizId);
    access.requireReader(module);
    List<Question> questions = questionRepository.findByQuizIdOrderByPositionAscIdAsc(quizId);
    Quiz quiz = module.getQuiz();
    return access.isStudent()
        ? mapper.toView(quiz, module.getId(), questions)
        : mapper.toResponse(quiz, module.getId(), questions);
  }

  private CourseModule findModule(Long moduleId) {
    return moduleRepository
        .findWithCourseAndQuizById(moduleId)
        .orElseThrow(() -> new NotFoundException("Module", moduleId));
  }

  /** Порог, лимит попыток и время влияют на уже сохранённые результаты, название нет. */
  private static boolean changesRules(Quiz quiz, QuizRequest request, int passingScore) {
    return !Objects.equals(quiz.getPassingScorePercent(), passingScore)
        || !Objects.equals(quiz.getMaxAttempts(), request.maxAttempts())
        || !Objects.equals(quiz.getTimeLimitMinutes(), request.timeLimitMinutes());
  }
}
