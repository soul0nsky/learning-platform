package ru.mifi.learning.exception;

import org.springframework.http.HttpStatus;

/** Запрос противоречит правилам платформы, например оценка выше максимума (400). */
public class BusinessRuleException extends ApiException {

  public BusinessRuleException(String code, String message) {
    super(HttpStatus.BAD_REQUEST, code, message);
  }
}
