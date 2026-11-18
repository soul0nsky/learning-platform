package ru.mifi.learning.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import ru.mifi.learning.entity.QuestionType;

/**
 * Частичное изменение: {@code null} значит «не менять», непустой {@code options} заменяет варианты
 * целиком.
 */
public record QuestionUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") String text,
    QuestionType type,
    @Min(1) @Max(100) Integer points,
    @Min(0) @Max(10_000) Integer position,
    @Size(min = 1) List<@Valid @NotNull AnswerOptionRequest> options) {}
