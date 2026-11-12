package ru.mifi.learning.dto;

/** Вариант ответа для студента: поля {@code correct} в типе нет совсем. */
public record AnswerOptionView(Long id, String text, int position) {}
