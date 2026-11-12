package ru.mifi.learning.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.NotificationResponse;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.entity.Notification;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.NotificationMapper;
import ru.mifi.learning.repository.NotificationRepository;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.NotificationService;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationServiceImpl implements NotificationService {

  private final NotificationRepository notificationRepository;
  private final CurrentUser currentUser;
  private final NotificationMapper mapper;

  @Override
  @Transactional(readOnly = true)
  public PageResponse<NotificationResponse> myNotifications(boolean unreadOnly, Pageable pageable) {
    Long userId = currentUser.id();
    Page<Notification> page =
        unreadOnly
            ? notificationRepository.findByRecipientIdAndReadFalse(userId, pageable)
            : notificationRepository.findByRecipientId(userId, pageable);
    return PageResponse.of(page.map(mapper::toResponse));
  }

  @Override
  @Transactional
  public NotificationResponse markRead(Long id) {
    // Поиск сразу по получателю: чужое уведомление неотличимо от несуществующего.
    Notification notification =
        notificationRepository
            .findByIdAndRecipientId(id, currentUser.id())
            .orElseThrow(() -> new NotFoundException("Notification", id));
    notification.markRead();
    log.info("notification read id={}", id);
    return mapper.toResponse(notification);
  }
}
