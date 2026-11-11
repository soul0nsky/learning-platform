package ru.mifi.learning.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.CourseModule;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {

  List<CourseModule> findByCourseIdOrderByOrderIndexAscIdAsc(Long courseId);

  /** Модуль теста: в {@code Quiz} обратного поля нет, связь ищется запросом. */
  Optional<CourseModule> findByQuizId(Long quizId);
}
