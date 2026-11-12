package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mifi.learning.dto.AssignmentResponse;
import ru.mifi.learning.dto.SubmissionResponse;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Submission;

/**
 * Вызывать только внутри транзакции сервиса. Студент и задание решения должны быть уже загружены
 * (графом репозитория или раньше в этой транзакции), иначе маппер сделает запрос на каждую строку.
 */
@Mapper(componentModel = "spring")
public interface AssignmentMapper {

  @Mapping(target = "lessonId", source = "lesson.id")
  AssignmentResponse toResponse(Assignment assignment);

  @Mapping(target = "assignmentId", source = "assignment.id")
  @Mapping(target = "assignmentTitle", source = "assignment.title")
  @Mapping(target = "studentId", source = "student.id")
  @Mapping(target = "studentName", source = "student.name")
  SubmissionResponse toResponse(Submission submission);
}
