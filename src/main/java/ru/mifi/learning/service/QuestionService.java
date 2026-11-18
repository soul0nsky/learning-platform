package ru.mifi.learning.service;

import ru.mifi.learning.dto.QuestionRequest;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.QuestionUpdateRequest;

/**
 * Вопросы теста с вариантами ответа; после первой попытки любое изменение даёт {@code QUIZ_LOCKED}.
 */
public interface QuestionService {

  /**
   * Вопрос должен иметь верный вариант, у одиночного выбора ровно один, иначе {@code
   * INVALID_QUESTION}.
   */
  QuestionResponse addQuestion(Long quizId, QuestionRequest request);

  /** Вопрос с верными ответами: только преподаватель курса и администратор. */
  QuestionResponse getQuestion(Long questionId);

  /** Частичное изменение; список вариантов, если передан, заменяет прежний целиком. */
  QuestionResponse updateQuestion(Long questionId, QuestionUpdateRequest request);

  void deleteQuestion(Long questionId);
}
