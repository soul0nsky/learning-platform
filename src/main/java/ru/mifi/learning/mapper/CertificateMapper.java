package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.entity.Certificate;

@Mapper(componentModel = "spring")
public interface CertificateMapper {

  // id курса и студента берутся у прокси без обращения к базе
  @Mapping(target = "courseId", source = "enrollment.course.id")
  @Mapping(target = "studentId", source = "enrollment.student.id")
  CertificateResponse toResponse(Certificate certificate);
}
