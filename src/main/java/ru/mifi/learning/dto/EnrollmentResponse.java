package ru.mifi.learning.dto;

import java.time.Instant;
import ru.mifi.learning.entity.EnrollmentStatus;

public record EnrollmentResponse(
    Long id,
    Long courseId,
    Long studentId,
    EnrollmentStatus status,
    Instant enrolledAt,
    Instant completedAt) {}
