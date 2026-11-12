package ru.mifi.learning.dto;

/**
 * Тест с вопросами: {@link QuizResponse} для преподавателя (с верными ответами) или {@link
 * QuizView} для студента (без них). Два отдельных типа, а не флаг сериализации: студенту верные
 * ответы не могут попасть в JSON по ошибке.
 */
public sealed interface QuizContent permits QuizResponse, QuizView {}
