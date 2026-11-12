package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import ru.mifi.learning.dto.NotificationResponse;
import ru.mifi.learning.entity.Notification;

@Mapper(componentModel = "spring")
public interface NotificationMapper {

  NotificationResponse toResponse(Notification notification);
}
