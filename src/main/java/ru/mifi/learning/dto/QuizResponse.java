package ru.mifi.learning.dto;

import java.util.List;

public record QuizResponse(
    Long id,
    Long moduleId,
    String title,
    Integer timeLimitMinutes,
    int passingScorePercent,
    Integer maxAttempts,
    List<QuestionResponse> questions)
    implements QuizContent {}
