package ru.mifi.learning.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.Lesson;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

  /** Уроки нескольких модулей одним запросом: второй шаг чтения курса со структурой. */
  List<Lesson> findByModuleIdInOrderByOrderIndexAscIdAsc(Collection<Long> moduleIds);

  List<Lesson> findByModuleIdOrderByOrderIndexAscIdAsc(Long moduleId);

  /** Урок вместе с модулем и курсом: для проверки прав; преподаватель курса остаётся прокси. */
  @EntityGraph(attributePaths = {"module", "module.course"})
  Optional<Lesson> findWithCourseById(Long id);

  /** Индекс для нового урока: следом за последним в модуле. */
  @Query("select coalesce(max(l.orderIndex), -1) + 1 from Lesson l where l.module.id = :moduleId")
  int nextOrderIndex(@Param("moduleId") Long moduleId);
}
