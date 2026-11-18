package ru.mifi.learning.service;

import ru.mifi.learning.dto.QuizContent;
import ru.mifi.learning.dto.QuizRequest;
import ru.mifi.learning.dto.QuizUpsertResult;

/** Тест модуля: параметры, удаление и чтение. Вопросы: {@link QuestionService}. */
public interface QuizService {

  /**
   * Создаёт тест модуля или заменяет его параметры. После первых попыток можно менять только
   * название: порог, лимит попыток и время уже применены к сохранённым результатам (QUIZ_LOCKED).
   */
  QuizUpsertResult saveQuiz(Long moduleId, QuizRequest request);

  /** Удаление вместе с вопросами; если у теста есть попытки, {@code QUIZ_LOCKED}. */
  void deleteQuiz(Long moduleId);

  /** Студенту курса без верных ответов, преподавателю курса и администратору с ними. */
  QuizContent getQuiz(Long quizId);
}
