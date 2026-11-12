package ru.mifi.learning.dto;

public record LessonResponse(
    Long id, Long moduleId, String title, String content, String videoUrl, int orderIndex) {}
