package ru.mifi.learning.repository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.SubmissionStatus;

public interface SubmissionRepository extends JpaRepository<Submission, Long> {

  boolean existsByAssignmentIdAndStudentId(Long assignmentId, Long studentId);

  /** Решения задания: студент грузится сразу. */
  @EntityGraph(attributePaths = {"student"})
  Page<Submission> findByAssignmentId(Long assignmentId, Pageable pageable);

  /** Решения задания с заданным статусом: студент грузится сразу. */
  @EntityGraph(attributePaths = {"student"})
  Page<Submission> findByAssignmentIdAndStatus(
      Long assignmentId, SubmissionStatus status, Pageable pageable);

  /** Решение с заданием, студентом и цепочкой до курса: для оценки; только to-one связи. */
  @EntityGraph(
      attributePaths = {
        "student",
        "assignment",
        "assignment.lesson",
        "assignment.lesson.module",
        "assignment.lesson.module.course"
      })
  Optional<Submission> findWithCourseById(Long id);

  /** Наибольшая выставленная оценка по заданию; {@code null}, если оценок нет. */
  @Query("select max(s.score) from Submission s where s.assignment.id = :assignmentId")
  Integer findMaxScoreByAssignmentId(@Param("assignmentId") Long assignmentId);

  /** Мои решения: задание грузится сразу. */
  @EntityGraph(attributePaths = {"assignment"})
  Page<Submission> findByStudentId(Long studentId, Pageable pageable);

  boolean existsByStudentId(Long studentId);

  boolean existsByAssignmentId(Long assignmentId);

  boolean existsByAssignmentLessonId(Long lessonId);

  boolean existsByAssignmentLessonModuleId(Long moduleId);

  boolean existsByAssignmentLessonModuleCourseId(Long courseId);
}
