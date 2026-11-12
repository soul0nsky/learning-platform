package ru.mifi.learning.service;

import ru.mifi.learning.dto.QuizContent;
import ru.mifi.learning.dto.QuizRequest;
import ru.mifi.learning.dto.QuizUpsertResult;

/** Тест модуля: параметры, удаление и чтение. Вопросы: {@link QuestionService}. */
public interface QuizService {

  /**
   * Создаёт тест модуля или заменяет его параметры. Параметры (название, время, порог, число
   * попыток) можно менять и после первых попыток: на вопросы и варианты это не влияет.
   */
  QuizUpsertResult saveQuiz(Long moduleId, QuizRequest request);

  /** Удаление вместе с вопросами; если у теста есть попытки, {@code QUIZ_LOCKED}. */
  void deleteQuiz(Long moduleId);

  /** Студенту курса без верных ответов, преподавателю курса и администратору с ними. */
  QuizContent getQuiz(Long quizId);
}
