package ru.mifi.learning.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Certificate;

public interface CertificateRepository extends JpaRepository<Certificate, Long> {

  Optional<Certificate> findByEnrollmentId(Long enrollmentId);

  Optional<Certificate> findByCode(UUID code);
}
