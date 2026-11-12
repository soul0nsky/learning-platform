package ru.mifi.learning.dto;

import java.time.Instant;

public record QuizSubmissionResponse(
    Long submissionId,
    Long quizId,
    Long studentId,
    String studentName,
    int attemptNo,
    int score,
    int maxScore,
    int percent,
    boolean passed,
    Instant takenAt) {}
