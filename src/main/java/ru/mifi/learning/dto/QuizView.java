package ru.mifi.learning.dto;

import java.util.List;

public record QuizView(
    Long id,
    Long moduleId,
    String title,
    Integer timeLimitMinutes,
    int passingScorePercent,
    Integer maxAttempts,
    List<QuestionView> questions)
    implements QuizContent {}
