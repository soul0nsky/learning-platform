package ru.mifi.learning.repository;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import ru.mifi.learning.entity.Course;

public interface CourseRepository
    extends JpaRepository<Course, Long>, JpaSpecificationExecutor<Course> {

  /** Страница каталога: категория и преподаватель грузятся тем же запросом, без N+1. */
  @Override
  @EntityGraph(attributePaths = {"category", "teacher"})
  Page<Course> findAll(Specification<Course> specification, Pageable pageable);

  /**
   * Курс с модулями и тестом модуля. Уроки сюда не входят: две коллекции-списка в одном запросе
   * дают {@code MultipleBagFetchException}, уроки читаются отдельно через {@link LessonRepository}.
   */
  @EntityGraph(attributePaths = {"modules", "modules.quiz"})
  Optional<Course> findWithModulesById(Long id);

  boolean existsByCategoryId(Long categoryId);

  boolean existsByTeacherId(Long teacherId);
}
