package ru.mifi.learning.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Submission;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

  boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

  /** Решения задания: студент грузится сразу. */
  @EntityGraph(attributePaths = {"student"})
  Page<Submission> findByAssignmentId(Long assignmentId, Pageable pageable);

  /** Мои решения: задание грузится сразу. */
  @EntityGraph(attributePaths = {"assignment"})
  Page<Submission> findByStudentId(Long studentId, Pageable pageable);

  boolean existsByStudentId(Long studentId);

  boolean existsByAssignmentId(Long assignmentId);

  boolean existsByAssignmentLessonId(Long lessonId);

  boolean existsByAssignmentLessonModuleId(Long moduleId);

  boolean existsByAssignmentLessonModuleCourseId(Long courseId);
}
