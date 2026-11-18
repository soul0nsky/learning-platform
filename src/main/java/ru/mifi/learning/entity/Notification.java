package ru.mifi.learning.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** Уведомление пользователя; пропадает вместе с пользователем средствами базы. */
@Entity
@Table(
    indexes = {@Index(name = "ix_notifications_user_id", columnList = "user_id")},
    name = "notifications")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Notification extends BaseEntity {

  @NotNull
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "user_id", nullable = false)
  @OnDelete(action = OnDeleteAction.CASCADE)
  private User recipient;

  @NotNull
  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 32)
  private NotificationType type;

  @NotBlank
  @Size(max = 500)
  @Column(nullable = false, length = 500)
  private String message;

  @Column(nullable = false)
  private boolean read;

  public Notification(User recipient, NotificationType type, String message) {
    this.recipient = recipient;
    this.type = type;
    this.message = message;
  }

  public void markRead() {
    this.read = true;
  }
}
