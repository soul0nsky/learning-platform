package ru.mifi.learning.dto.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Строка занимает в UTF-8 не больше {@link #value()} байт. Нужна для пароля: BCrypt принимает не
 * больше 72 байт, а кириллический символ занимает два, поэтому {@code @Size} здесь не помогает.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaxUtf8BytesValidator.class)
public @interface MaxUtf8Bytes {

  int value();

  String message() default "не должно занимать больше {value} байт в UTF-8";

  Class<?>[] groups() default {};

  Class<? extends Payload>[] payload() default {};
}
