package ru.mifi.learning.dto;

/**
 * Статистика курса. Средние равны {@code null}, если усреднять нечего (нет отзывов или попыток).
 * Собирается JPQL-запросом {@code select new}: счётчики приходят как {@code Long}.
 */
public record CourseStats(
    long enrolled,
    long completed,
    Double avgRating,
    Double avgQuizPercent,
    long submissionsPending,
    long submissionsGraded) {}
