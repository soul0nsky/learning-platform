package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

/** Без {@code orderIndex} урок встаёт последним в модуле. */
public record LessonRequest(
    @NotBlank @Size(max = 200) String title,
    @Size(max = 100000) String content,
    @URL @Size(max = 500) String videoUrl,
    @Min(0) @Max(10_000) Integer orderIndex) {}
