package ru.mifi.learning.dto;

/**
 * Строка рейтинга курса; {@code overall} равно среднему по заданиям и тестам; если есть только одно
 * из двух, берётся оно.
 */
public record TopStudent(
    Long studentId,
    String name,
    Double avgAssignmentPercent,
    Double avgBestQuizPercent,
    double overall) {}
