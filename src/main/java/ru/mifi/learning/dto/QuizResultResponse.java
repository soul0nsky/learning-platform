package ru.mifi.learning.dto;

import java.time.Instant;

public record QuizResultResponse(
    Long submissionId,
    int attemptNo,
    int score,
    int maxScore,
    int percent,
    boolean passed,
    Instant takenAt) {}
