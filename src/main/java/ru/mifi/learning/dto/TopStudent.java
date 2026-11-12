package ru.mifi.learning.dto;

/**
 * Строка рейтинга курса; {@code overall} среднее по заданиям и тестам, а если есть только одно из
 * двух, оно само.
 */
public record TopStudent(
    Long studentId,
    String name,
    Double avgAssignmentPercent,
    Double avgBestQuizPercent,
    double overall) {}
