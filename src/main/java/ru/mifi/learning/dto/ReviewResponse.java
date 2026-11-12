package ru.mifi.learning.dto;

import java.time.Instant;

public record ReviewResponse(
    Long id, Long courseId, UserRef author, int rating, String comment, Instant createdAt) {}
