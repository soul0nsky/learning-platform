package ru.mifi.learning.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Assignment;

public interface AssignmentRepository extends JpaRepository<Assignment, Long> {

  List<Assignment> findByLessonId(Long lessonId);
}
