package ru.mifi.learning.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import ru.mifi.learning.entity.QuestionType;

/**
 * Вопрос сразу с вариантами. Без {@code points} вопрос стоит 1 балл, без {@code position} встаёт
 * последним.
 */
public record QuestionRequest(
    @NotBlank String text,
    @NotNull QuestionType type,
    @Min(1) @Max(100) Integer points,
    @Min(0) @Max(10_000) Integer position,
    @NotEmpty List<@Valid @NotNull AnswerOptionRequest> options) {}
