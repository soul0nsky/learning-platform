package ru.mifi.learning.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Верхнюю границу оценки задаёт задание, поэтому её проверяет сервис, а не аннотация. */
public record GradeRequest(@NotNull @Min(0) Integer score, @Size(max = 5000) String feedback) {}
