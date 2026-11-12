package ru.mifi.learning.dto;

/** Промежуточная строка рейтинга: лучшая попытка студента в одном тесте курса. */
public record StudentQuizBest(Long studentId, String name, Long quizId, Integer bestPercent) {}
