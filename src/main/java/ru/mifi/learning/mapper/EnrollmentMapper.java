package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mifi.learning.dto.EnrollmentResponse;
import ru.mifi.learning.entity.Enrollment;

@Mapper(componentModel = "spring")
public interface EnrollmentMapper {

  // id курса и студента берутся у прокси без обращения к базе
  @Mapping(target = "courseId", source = "course.id")
  @Mapping(target = "studentId", source = "student.id")
  EnrollmentResponse toResponse(Enrollment enrollment);
}
