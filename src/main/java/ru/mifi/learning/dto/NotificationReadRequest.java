package ru.mifi.learning.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;

/** Тело PATCH уведомления: вернуть его в «непрочитанные» нельзя, допустимо только {@code true}. */
public record NotificationReadRequest(
    @NotNull @AssertTrue(message = "можно только пометить прочитанным") Boolean read) {}
