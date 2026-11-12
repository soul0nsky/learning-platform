package ru.mifi.learning.service;

import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.QuizResultResponse;
import ru.mifi.learning.dto.QuizSubmissionResponse;

/** Прохождение теста студентом и просмотр результатов. */
public interface QuizAttemptService {

  /**
   * Записанный на курс студент отвечает на вопросы теста: {@code answers} это вопрос и выбранные
   * варианты. Ответ про чужой вопрос или вариант даёт {@code INVALID_ANSWER}, исчерпанный лимит
   * {@code ATTEMPTS_EXCEEDED}.
   */
  QuizResultResponse takeQuiz(Long quizId, Map<Long, Set<Long>> answers);

  /** Попытки теста: преподаватель курса или администратор. */
  PageResponse<QuizSubmissionResponse> submissionsOfQuiz(Long quizId, Pageable pageable);

  /** Попытки студента: сам студент или администратор. */
  PageResponse<QuizSubmissionResponse> submissionsOfStudent(Long studentId, Pageable pageable);
}
