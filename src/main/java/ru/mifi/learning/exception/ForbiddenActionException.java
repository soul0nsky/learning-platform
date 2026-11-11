package ru.mifi.learning.exception;

import org.springframework.http.HttpStatus;

/** Роль подходит, но ресурс чужой (403). */
public class ForbiddenActionException extends ApiException {

  public ForbiddenActionException(String code, String message) {
    super(HttpStatus.FORBIDDEN, code, message);
  }
}
