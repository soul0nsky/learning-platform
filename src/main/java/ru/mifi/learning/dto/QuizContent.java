package ru.mifi.learning.dto;

/**
 * Тест с вопросами: {@link QuizResponse} для преподавателя (с верными ответами) или {@link
 * QuizView} для студента (без них). Типы разные, поэтому верные ответы не попадут в JSON студента
 * даже по ошибке.
 */
public sealed interface QuizContent permits QuizResponse, QuizView {}
