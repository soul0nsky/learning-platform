package ru.mifi.learning.dto;

import java.time.Instant;
import java.util.UUID;

public record CertificateResponse(
    Long id, UUID code, Instant issuedAt, int finalScorePercent, Long courseId, Long studentId) {}
