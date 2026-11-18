package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

/** Частичное обновление урока: {@code null} означает «не менять». */
public record LessonUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") @Size(max = 200) String title,
    @Size(max = 100000) String content,
    @URL @Size(max = 500) String videoUrl,
    @Min(0) @Max(10_000) Integer orderIndex) {}
