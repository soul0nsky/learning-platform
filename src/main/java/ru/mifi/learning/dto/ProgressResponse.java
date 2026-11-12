package ru.mifi.learning.dto;

public record ProgressResponse(
    Long enrollmentId, long completedLessons, long totalLessons, int percent) {}
