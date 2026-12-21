package ru.mifi.learning.exception;

import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;

/**
 * Соответствие имени ограничения БД коду ошибки 409. Общий код дают неизвестные имена и
 * ограничения, для которых отдельный код не нужен: они перечислены явно, чтобы тест сверял полный
 * список.
 *
 * <p>Уникальность колонок {@code @OneToOne} (модуль и тест, запись и сертификат) Hibernate задаёт
 * сам и называет по-разному в режимах create и update, поэтому она не маппится: эти дубли отсекает
 * сервис, а ограничение БД остаётся страховкой с общим кодом.
 */
public final class ConstraintErrorCodes {

  public static final String UNKNOWN = "CONSTRAINT_VIOLATION";

  private static final Map<String, String> CODES =
      Map.ofEntries(
          Map.entry("uk_users_email", "EMAIL_TAKEN"),
          Map.entry("uk_categories_name", "NAME_TAKEN"),
          Map.entry("uk_tags_name", "NAME_TAKEN"),
          Map.entry("uk_enrollment_student_course", "ALREADY_ENROLLED"),
          Map.entry("uk_submission_assignment_student", "ALREADY_SUBMITTED"),
          Map.entry("uk_quiz_submission_attempt", "ATTEMPT_CONFLICT"),
          Map.entry("uk_course_review_student_course", "ALREADY_REVIEWED"),
          Map.entry("uk_lesson_progress_enrollment_lesson", UNKNOWN),
          Map.entry("uk_certificates_code", UNKNOWN));

  private ConstraintErrorCodes() {}

  /** Ищет в цепочке причин нарушение ограничения Hibernate и переводит его имя в код. */
  public static String codeFor(Throwable failure) {
    for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
      if (cause instanceof ConstraintViolationException violation
          && violation.getConstraintName() != null) {
        return CODES.getOrDefault(violation.getConstraintName(), UNKNOWN);
      }
    }
    return UNKNOWN;
  }
}
