package ru.mifi.learning.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

  Page<Notification> findByRecipientId(Long recipientId, Pageable pageable);

  Page<Notification> findByRecipientIdAndReadFalse(Long recipientId, Pageable pageable);

  Optional<Notification> findByIdAndRecipientId(Long id, Long recipientId);

  long countByRecipientIdAndReadFalse(Long recipientId);

  /** Идентификаторы студентов курса: без загрузки пользователей и записей. */
  @Query("select e.student.id from Enrollment e where e.course.id = :courseId")
  List<Long> findStudentIdsByCourseId(@Param("courseId") Long courseId);
}
