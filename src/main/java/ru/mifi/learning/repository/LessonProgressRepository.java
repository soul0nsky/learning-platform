package ru.mifi.learning.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.LessonProgress;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {

  boolean existsByEnrollmentIdAndLessonId(Long enrollmentId, Long lessonId);

  List<LessonProgress> findByEnrollmentId(Long enrollmentId);

  long countByEnrollmentId(Long enrollmentId);

  boolean existsByLessonId(Long lessonId);

  boolean existsByLessonModuleId(Long moduleId);
}
