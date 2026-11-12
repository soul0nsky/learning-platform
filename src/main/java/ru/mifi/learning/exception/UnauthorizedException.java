package ru.mifi.learning.exception;

import org.springframework.http.HttpStatus;

/** Нет аутентификации или неверные учётные данные (401). */
public class UnauthorizedException extends ApiException {

  public UnauthorizedException(String code, String message) {
    super(HttpStatus.UNAUTHORIZED, code, message);
  }
}
