package ru.mifi.learning.exception;

import java.time.Instant;
import java.util.List;

/** Тело ответа с ошибкой. */
public record ErrorDto(
    Instant timestamp,
    int status,
    String error,
    String message,
    String path,
    List<FieldErrorDto> fieldErrors) {}
