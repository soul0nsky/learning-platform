package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.Set;

/**
 * {@code teacherId} обязателен только администратору: преподаватель создаёт курс себе. {@code
 * tagIds} необязателен.
 */
public record CourseCreateRequest(
    @NotBlank @Size(max = 200) String title,
    @Size(max = 10000) String description,
    @NotNull Long categoryId,
    Long teacherId,
    @Min(1) @Max(52) Integer durationWeeks,
    LocalDate startDate,
    Set<@NotNull Long> tagIds) {}
