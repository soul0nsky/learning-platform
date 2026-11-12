package ru.mifi.learning.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.entity.Certificate;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

  Optional<Certificate> findByEnrollmentId(Long enrollmentId);

  Optional<Certificate> findByCode(UUID code);

  /**
   * Сертификаты студента проекцией: сущности не грузятся, идентификаторы берутся из внешних ключей.
   */
  @Query(
      "select new ru.mifi.learning.dto.CertificateResponse("
          + "c.id, c.code, c.issuedAt, c.finalScorePercent, e.course.id, e.student.id)"
          + " from Certificate c join c.enrollment e where e.student.id = :studentId"
          + " order by c.issuedAt desc, c.id desc")
  List<CertificateResponse> findAllByStudentId(@Param("studentId") Long studentId);
}
