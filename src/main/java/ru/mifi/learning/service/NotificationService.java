package ru.mifi.learning.service;

import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.NotificationResponse;
import ru.mifi.learning.dto.PageResponse;

/** Уведомления текущего пользователя; создаёт их только слушатель доменных событий. */
public interface NotificationService {

  /** Свои уведомления; {@code unreadOnly} оставляет только непрочитанные. */
  PageResponse<NotificationResponse> myNotifications(boolean unreadOnly, Pageable pageable);

  /** Помечает своё уведомление прочитанным; чужое и несуществующее одинаково дают 404. */
  NotificationResponse markRead(Long id);
}
