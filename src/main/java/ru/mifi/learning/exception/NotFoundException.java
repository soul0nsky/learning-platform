package ru.mifi.learning.exception;

import java.util.Locale;
import org.springframework.http.HttpStatus;

/** Сущность не найдена (404); код строится из имени сущности: {@code COURSE_NOT_FOUND}. */
public class NotFoundException extends ApiException {

  public NotFoundException(String entity, Object id) {
    super(
        HttpStatus.NOT_FOUND,
        entity.toUpperCase(Locale.ROOT) + "_NOT_FOUND",
        entity + " с идентификатором " + id + " не найден");
  }

  private NotFoundException(String entity, String message) {
    super(HttpStatus.NOT_FOUND, entity.toUpperCase(Locale.ROOT) + "_NOT_FOUND", message);
  }

  /** Тот же код {@code <ENTITY>_NOT_FOUND}, но со своим текстом, когда искали не по id. */
  public static NotFoundException withMessage(String entity, String message) {
    return new NotFoundException(entity, message);
  }
}
