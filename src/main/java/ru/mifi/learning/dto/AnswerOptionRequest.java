package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Вариант ответа в теле вопроса; без {@code position} варианты идут в порядке передачи. */
public record AnswerOptionRequest(
    @NotBlank @Size(max = 1000) String text,
    @NotNull Boolean correct,
    @Min(0) @Max(10_000) Integer position) {}
