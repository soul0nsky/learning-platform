package ru.mifi.learning.exception;

import org.springframework.http.HttpStatus;

/** Конфликт состояния: дубль, занято, устаревшая версия (409). */
public class ConflictException extends ApiException {

  public ConflictException(String code, String message) {
    super(HttpStatus.CONFLICT, code, message);
  }
}
