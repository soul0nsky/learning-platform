package ru.mifi.learning.dto;

import jakarta.validation.constraints.NotNull;
import java.util.Map;
import java.util.Set;

/** Ответы студента: идентификаторы выбранных вариантов по идентификатору вопроса. */
public record TakeQuizRequest(@NotNull Map<@NotNull Long, @NotNull Set<@NotNull Long>> answers) {}
