package ru.mifi.learning.exception;

import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;

/** Соответствие имени ограничения БД коду ошибки 409; неизвестное имя даёт общий код. */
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
          Map.entry("uk_modules_quiz", UNKNOWN),
          Map.entry("uk_certificates_enrollment", "ALREADY_COMPLETED"),
          Map.entry("uk_certificates_code", UNKNOWN),
          // Hibernate помечает колонку внешнего ключа @OneToOne уникальной сам и отбрасывает
          // одноимённый @UniqueConstraint. Имя зависит от режима: при create PostgreSQL даёт
          // <таблица>_<колонка>_key, при update Hibernate даёт детерминированный uk<хеш>.
          Map.entry("modules_quiz_id_key", UNKNOWN),
          Map.entry("ukt7xkf8cocm6tdugge1pm5acwv", UNKNOWN),
          Map.entry("certificates_enrollment_id_key", "ALREADY_COMPLETED"),
          Map.entry("uk21ynuw4yilrbsr1nhm5mb9lre", "ALREADY_COMPLETED"));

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
