package ru.mifi.learning.dto;

/** Итог {@code PUT}: тест создан (201) или заменены параметры существующего (200). */
public record QuizUpsertResult(QuizResponse quiz, boolean created) {}
