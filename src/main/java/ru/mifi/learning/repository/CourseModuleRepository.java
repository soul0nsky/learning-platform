package ru.mifi.learning.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.CourseModule;

public interface CourseModuleRepository extends JpaRepository<CourseModule, Long> {

  List<CourseModule> findByCourseIdOrderByOrderIndexAscIdAsc(Long courseId);

  /** Модуль вместе с курсом: для проверки прав; преподаватель курса остаётся прокси с id. */
  @EntityGraph(attributePaths = {"course"})
  Optional<CourseModule> findWithCourseById(Long id);

  /** Индекс для нового модуля: следом за последним, без дыр при пустом курсе. */
  @Query(
      "select coalesce(max(m.orderIndex), -1) + 1 from CourseModule m where m.course.id = :courseId")
  int nextOrderIndex(@Param("courseId") Long courseId);

  /** Модуль теста: в {@code Quiz} обратного поля нет, связь ищется запросом. */
  Optional<CourseModule> findByQuizId(Long quizId);

  /** Модуль с курсом и тестом: обе связи к одному, коллекций в графе нет. */
  @EntityGraph(attributePaths = {"course", "quiz"})
  Optional<CourseModule> findWithCourseAndQuizById(Long id);

  /** Модуль теста вместе с курсом и самим тестом: проверка прав и параметры за один запрос. */
  @EntityGraph(attributePaths = {"course", "quiz"})
  Optional<CourseModule> findWithCourseAndQuizByQuizId(Long quizId);
}
