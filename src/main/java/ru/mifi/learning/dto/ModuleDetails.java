package ru.mifi.learning.dto;

import java.util.List;

public record ModuleDetails(
    Long id, String title, int orderIndex, QuizRef quiz, List<LessonSummary> lessons) {}
