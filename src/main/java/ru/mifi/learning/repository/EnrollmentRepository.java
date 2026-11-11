package ru.mifi.learning.repository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Enrollment;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

  boolean existsByStudentIdAndCourseId(Long studentId, Long courseId);

  Optional<Enrollment> findByStudentIdAndCourseId(Long studentId, Long courseId);

  /** Студенты курса: пользователь грузится сразу. */
  @EntityGraph(attributePaths = {"student"})
  Page<Enrollment> findByCourseId(Long courseId, Pageable pageable);

  /** Курсы студента: курс грузится сразу. */
  @EntityGraph(attributePaths = {"course"})
  Page<Enrollment> findByStudentId(Long studentId, Pageable pageable);

  boolean existsByCourseId(Long courseId);

  boolean existsByStudentId(Long studentId);
}
