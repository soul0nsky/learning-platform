package ru.mifi.learning.dto;

/** Вариант ответа для преподавателя: с признаком верного. */
public record AnswerOptionResponse(Long id, String text, boolean correct, int position) {}
