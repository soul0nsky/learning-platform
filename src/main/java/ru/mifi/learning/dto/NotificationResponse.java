package ru.mifi.learning.dto;

import java.time.Instant;
import ru.mifi.learning.entity.NotificationType;

public record NotificationResponse(
    Long id, NotificationType type, String message, boolean read, Instant createdAt) {}
