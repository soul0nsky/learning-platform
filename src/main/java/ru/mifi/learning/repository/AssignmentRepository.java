package ru.mifi.learning.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Assignment;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

  List<Assignment> findByLessonId(Long lessonId);

  List<Assignment> findByLessonIdOrderByIdAsc(Long lessonId);

  /** Задание вместе с уроком, модулем и курсом: для проверки прав; только to-one связи. */
  @EntityGraph(attributePaths = {"lesson", "lesson.module", "lesson.module.course"})
  Optional<Assignment> findWithCourseById(Long id);
}
