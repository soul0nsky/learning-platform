package ru.mifi.learning.dto;

/** Промежуточная строка успеваемости: лучшая попытка студента в одном тесте курса. */
public record CourseQuizBest(Long courseId, Long quizId, Integer bestPercent) {}
