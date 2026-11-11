package ru.mifi.learning.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Базовое бизнес-исключение: статус, машинный код и человекочитаемое сообщение. */
@Getter
public abstract class ApiException extends RuntimeException {

  private final HttpStatus status;
  private final String code;

  protected ApiException(HttpStatus status, String code, String message) {
    super(message);
    this.status = status;
    this.code = code;
  }
}
