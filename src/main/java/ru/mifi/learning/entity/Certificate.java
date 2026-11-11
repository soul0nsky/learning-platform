package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** Сертификат о завершении курса; он владеет связью один-к-одному с записью. */
@Entity
@Table(
    name = "certificates",
    uniqueConstraints = @UniqueConstraint(name = "uk_certificates_code", columnNames = "code"))
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Certificate extends BaseEntity {

  /** Уникальность {@code enrollment_id} Hibernate задаёт сам для любого {@code @OneToOne}. */
  @NotNull
  @OneToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "enrollment_id", nullable = false)
  private Enrollment enrollment;

  @NotNull
  @Column(nullable = false)
  private UUID code;

  @NotNull
  @Column(name = "issued_at", nullable = false)
  private Instant issuedAt;

  @Min(0)
  @Max(100)
  @Column(name = "final_score_percent", nullable = false)
  private int finalScorePercent;

  public Certificate(Enrollment enrollment, UUID code, Instant issuedAt, int finalScorePercent) {
    this.enrollment = enrollment;
    this.code = code;
    this.issuedAt = issuedAt;
    this.finalScorePercent = finalScorePercent;
  }
}
