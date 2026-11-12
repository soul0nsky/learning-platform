package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.entity.User;

@Mapper(componentModel = "spring")
public interface UserMapper {

  UserResponse toResponse(User user);
}
