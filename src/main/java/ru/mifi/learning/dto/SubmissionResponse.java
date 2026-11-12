package ru.mifi.learning.dto;

import java.time.Instant;
import ru.mifi.learning.entity.SubmissionStatus;

public record SubmissionResponse(
    Long id,
    Long assignmentId,
    String assignmentTitle,
    Long studentId,
    String studentName,
    String content,
    Instant submittedAt,
    boolean late,
    SubmissionStatus status,
    Integer score,
    String feedback,
    Instant gradedAt) {}
