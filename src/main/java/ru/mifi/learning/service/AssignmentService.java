package ru.mifi.learning.service;

import java.util.List;
import ru.mifi.learning.dto.AssignmentRequest;
import ru.mifi.learning.dto.AssignmentResponse;
import ru.mifi.learning.dto.AssignmentUpdateRequest;

/** Задания к урокам: правит преподаватель курса или администратор, читают и записанные студенты. */
public interface AssignmentService {

  AssignmentResponse create(Long lessonId, AssignmentRequest request);

  AssignmentResponse get(Long assignmentId);

  /** Задания урока по порядку создания; читают те же, кто может читать задание. */
  List<AssignmentResponse> listByLesson(Long lessonId);

  AssignmentResponse update(Long assignmentId, AssignmentUpdateRequest request);

  /** Задание с решениями не удаляется: 409. */
  void delete(Long assignmentId);
}
