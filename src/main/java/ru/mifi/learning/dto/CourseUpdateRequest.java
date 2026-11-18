package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * Частичное обновление: {@code null} означает «не менять». {@code version} задаёт версию курса,
 * которую клиент прочитал; при несовпадении с текущей обновление отклоняется.
 */
public record CourseUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") @Size(max = 200) String title,
    @Size(max = 10000) String description,
    Long categoryId,
    Long teacherId,
    @Min(1) @Max(52) Integer durationWeeks,
    LocalDate startDate,
    @NotNull Long version) {}
