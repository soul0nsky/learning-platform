package ru.mifi.learning.dto;

public record ModuleResponse(
    Long id, Long courseId, String title, String description, int orderIndex) {}
