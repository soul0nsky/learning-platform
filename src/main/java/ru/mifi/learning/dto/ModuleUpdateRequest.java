package ru.mifi.learning.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Частичное обновление модуля: {@code null} означает «не менять». */
public record ModuleUpdateRequest(
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") @Size(max = 200) String title,
    @Size(max = 2000) String description,
    @Min(0) @Max(10_000) Integer orderIndex) {}
