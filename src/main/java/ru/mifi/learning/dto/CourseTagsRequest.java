package ru.mifi.learning.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Set;

/** Полный новый набор тегов курса; пустой набор снимает все теги. */
public record CourseTagsRequest(@NotNull Set<@NotNull Long> tagIds) {}
