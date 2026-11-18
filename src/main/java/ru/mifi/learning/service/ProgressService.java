package ru.mifi.learning.service;

import java.util.List;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.dto.ProgressResponse;

public interface ProgressService {

  /** Отмечает урок пройденным; повторный вызов ничего не меняет и возвращает тот же прогресс. */
  ProgressResponse completeLesson(Long enrollmentId, Long lessonId);

  /**
   * Завершает курс для записи и выдаёт сертификат. Итоговая оценка: среднее по тестам курса лучших
   * процентов студента (тесты без попыток не учитываются); если попыток нет совсем, 100.
   */
  CertificateResponse issueCertificate(Long enrollmentId);

  List<CertificateResponse> certificatesOf(Long studentId);

  /** Сертификат записи: владелец записи, преподаватель курса, администратор. */
  CertificateResponse certificateOf(Long enrollmentId);
}
