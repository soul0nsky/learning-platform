package ru.mifi.learning.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

  Page<Notification> findByRecipientId(Long recipientId, Pageable pageable);

  long countByRecipientIdAndReadFalse(Long recipientId);
}
