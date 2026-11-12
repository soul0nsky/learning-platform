package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Без {@code maxScore} задание получает максимум по умолчанию 100 баллов. */
public record AssignmentRequest(
    @NotBlank @Size(max = 200) String title,
    @Size(max = 100000) String description,
    Instant dueDate,
    @Min(1) @Max(1000) Integer maxScore) {}
