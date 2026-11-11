package ru.mifi.learning.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Lesson;

public interface LessonRepository extends JpaRepository<Lesson, Long> {

  /** Уроки нескольких модулей одним запросом: второй шаг чтения курса со структурой. */
  List<Lesson> findByModuleIdInOrderByOrderIndexAscIdAsc(Collection<Long> moduleIds);

  List<Lesson> findByModuleIdOrderByOrderIndexAscIdAsc(Long moduleId);
}
