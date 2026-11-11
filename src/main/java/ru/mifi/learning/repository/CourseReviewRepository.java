package ru.mifi.learning.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.CourseReview;

public interface CourseReviewRepository extends JpaRepository<CourseReview, Long> {

  boolean existsByCourseIdAndStudentId(Long courseId, Long studentId);

  @EntityGraph(attributePaths = {"student"})
  Page<CourseReview> findByCourseId(Long courseId, Pageable pageable);

  boolean existsByCourseId(Long courseId);

  boolean existsByStudentId(Long studentId);
}
