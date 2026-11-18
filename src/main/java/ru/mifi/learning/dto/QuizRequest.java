package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Параметры теста при создании или замене. Без {@code passingScorePercent} порог 60 %, без {@code
 * maxAttempts} число попыток не ограничено. {@code timeLimitMinutes} хранится для клиента, сервер
 * время попытки не проверяет.
 */
public record QuizRequest(
    @NotBlank @Size(max = 200) String title,
    @Min(1) @Max(300) Integer timeLimitMinutes,
    @Min(0) @Max(100) Integer passingScorePercent,
    @Min(1) Integer maxAttempts) {}
