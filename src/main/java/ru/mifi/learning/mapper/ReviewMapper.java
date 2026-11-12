package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mifi.learning.dto.ReviewResponse;
import ru.mifi.learning.dto.UserRef;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.User;

@Mapper(componentModel = "spring")
public interface ReviewMapper {

  // id курса берётся у прокси без обращения к базе; автор загружен графом репозитория
  @Mapping(target = "courseId", source = "course.id")
  @Mapping(target = "author", source = "student")
  ReviewResponse toResponse(CourseReview review);

  UserRef toRef(User user);
}
