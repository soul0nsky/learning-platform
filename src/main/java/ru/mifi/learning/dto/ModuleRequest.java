package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Без {@code orderIndex} модуль встаёт последним. */
public record ModuleRequest(
    @NotBlank @Size(max = 200) String title,
    @Size(max = 2000) String description,
    @Min(0) @Max(10_000) Integer orderIndex) {}
