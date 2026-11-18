package ru.mifi.learning.dto.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

/** Проверка для {@link MaxUtf8Bytes}; {@code null} пропускает, как остальные ограничения. */
public class MaxUtf8BytesValidator implements ConstraintValidator<MaxUtf8Bytes, String> {

  private int max;

  @Override
  public void initialize(MaxUtf8Bytes annotation) {
    max = annotation.value();
  }

  @Override
  public boolean isValid(String value, ConstraintValidatorContext context) {
    return value == null || value.getBytes(StandardCharsets.UTF_8).length <= max;
  }
}
