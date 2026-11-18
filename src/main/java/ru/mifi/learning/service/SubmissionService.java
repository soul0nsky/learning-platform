package ru.mifi.learning.service;

import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.GradeRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.SubmissionResponse;
import ru.mifi.learning.entity.SubmissionStatus;

/** Решения заданий: отправка студентом, оценка преподавателем, просмотр. */
public interface SubmissionService {

  /** Только записанный на курс студент и только одно решение на задание. */
  SubmissionResponse submit(Long assignmentId, String content);

  /** Решение видят автор, преподаватель курса и администратор. */
  SubmissionResponse get(Long submissionId);

  /** Оценка от 0 до {@code maxScore} задания; статус решения становится GRADED. */
  SubmissionResponse grade(Long submissionId, GradeRequest request);

  /** Решения задания для преподавателя курса или администратора; {@code status} необязателен. */
  PageResponse<SubmissionResponse> submissionsOf(
      Long assignmentId, SubmissionStatus status, Pageable pageable);

  /** Решения студента с оценками: сам студент или администратор. */
  PageResponse<SubmissionResponse> mySubmissions(Long userId, Pageable pageable);
}
