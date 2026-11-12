package ru.mifi.learning.mapper;

import java.util.List;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mifi.learning.dto.AnswerOptionResponse;
import ru.mifi.learning.dto.AnswerOptionView;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.QuestionView;
import ru.mifi.learning.dto.QuizResponse;
import ru.mifi.learning.dto.QuizResultResponse;
import ru.mifi.learning.dto.QuizSubmissionResponse;
import ru.mifi.learning.dto.QuizView;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.QuizSubmission;

/**
 * Вызывать только внутри транзакции сервиса. Вопросы приходят готовыми, вместе с вариантами (запрос
 * репозитория): коллекцию {@code Quiz.questions} маппер не трогает. Для студента есть методы {@code
 * toView}: в их типах нет поля {@code correct}.
 */
@Mapper(componentModel = "spring")
public interface QuizMapper {

  AnswerOptionResponse toResponse(AnswerOption option);

  AnswerOptionView toView(AnswerOption option);

  QuestionResponse toResponse(Question question);

  QuestionView toView(Question question);

  @Mapping(target = "id", source = "quiz.id")
  @Mapping(target = "title", source = "quiz.title")
  @Mapping(target = "timeLimitMinutes", source = "quiz.timeLimitMinutes")
  @Mapping(target = "passingScorePercent", source = "quiz.passingScorePercent")
  @Mapping(target = "maxAttempts", source = "quiz.maxAttempts")
  @Mapping(target = "questions", source = "questions")
  QuizResponse toResponse(Quiz quiz, Long moduleId, List<Question> questions);

  @Mapping(target = "id", source = "quiz.id")
  @Mapping(target = "title", source = "quiz.title")
  @Mapping(target = "timeLimitMinutes", source = "quiz.timeLimitMinutes")
  @Mapping(target = "passingScorePercent", source = "quiz.passingScorePercent")
  @Mapping(target = "maxAttempts", source = "quiz.maxAttempts")
  @Mapping(target = "questions", source = "questions")
  QuizView toView(Quiz quiz, Long moduleId, List<Question> questions);

  @Mapping(target = "submissionId", source = "id")
  QuizResultResponse toResult(QuizSubmission submission);

  @Mapping(target = "submissionId", source = "id")
  @Mapping(target = "quizId", source = "quiz.id")
  @Mapping(target = "studentId", source = "student.id")
  @Mapping(target = "studentName", source = "student.name")
  QuizSubmissionResponse toResponse(QuizSubmission submission);
}
