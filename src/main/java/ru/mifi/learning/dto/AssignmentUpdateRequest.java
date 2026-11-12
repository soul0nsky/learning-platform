package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.Instant;

/** Частичное обновление задания: {@code null} означает «не менять». */
public record AssignmentUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") @Size(max = 200) String title,
    @Size(max = 100000) String description,
    Instant dueDate,
    @Min(1) @Max(1000) Integer maxScore) {}
