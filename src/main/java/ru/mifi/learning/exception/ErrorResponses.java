package ru.mifi.learning.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

/** Сборка {@code ResponseEntity<ErrorDto>} для обработчиков ошибок. */
final class ErrorResponses {

  private ErrorResponses() {}

  static ResponseEntity<ErrorDto> body(
      HttpStatus status,
      String code,
      String message,
      HttpServletRequest request,
      List<FieldErrorDto> fieldErrors) {
    ErrorDto dto =
        new ErrorDto(Instant.now(), status.value(), code, message, path(request), fieldErrors);
    return ResponseEntity.status(status).body(dto);
  }

  static ResponseEntity<ErrorDto> body(
      HttpStatus status, String code, String message, HttpServletRequest request) {
    return body(status, code, message, request, List.of());
  }

  static ResponseEntity<ErrorDto> validationFailed(
      List<FieldErrorDto> errors, HttpServletRequest request) {
    return body(
        HttpStatus.BAD_REQUEST,
        "VALIDATION_FAILED",
        "Запрос содержит некорректные данные",
        request,
        errors);
  }

  static ResponseEntity<ErrorDto> unauthorized(HttpServletRequest request) {
    return body(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED", "Требуется аутентификация", request);
  }

  static String path(HttpServletRequest request) {
    return request.getRequestURI();
  }

  static String lastNode(String propertyPath) {
    return propertyPath.substring(propertyPath.lastIndexOf('.') + 1);
  }
}
