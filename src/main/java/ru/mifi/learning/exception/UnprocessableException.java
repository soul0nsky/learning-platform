package ru.mifi.learning.exception;

import org.springframework.http.HttpStatus;

/** Запрос понятен, но роль участника не подходит (422). */
public class UnprocessableException extends ApiException {

  public UnprocessableException(String code, String message) {
    super(HttpStatus.UNPROCESSABLE_ENTITY, code, message);
  }
}
