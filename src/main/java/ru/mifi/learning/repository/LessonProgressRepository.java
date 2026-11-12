package ru.mifi.learning.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.LessonProgress;

public interface LessonProgressRepository extends JpaRepository<LessonProgress, Long> {

  boolean existsByEnrollmentIdAndLessonId(Long enrollmentId, Long lessonId);

  List<LessonProgress> findByEnrollmentId(Long enrollmentId);

  long countByEnrollmentId(Long enrollmentId);

  boolean existsByLessonId(Long lessonId);

  boolean existsByLessonModuleId(Long moduleId);

  /** Всего уроков в курсе: знаменатель процента прогресса. */
  @Query("select count(l) from Lesson l where l.module.course.id = :courseId")
  long countLessonsOfCourse(@Param("courseId") Long courseId);

  @Query(
      "select count(l) > 0 from Lesson l where l.id = :lessonId and l.module.course.id = :courseId")
  boolean lessonBelongsToCourse(@Param("lessonId") Long lessonId, @Param("courseId") Long courseId);
}
