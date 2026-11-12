package ru.mifi.learning.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

  /**
   * Курс для чтения целиком: модули с тестом, категория и преподаватель одним запросом. Теги сюда
   * не входят: join двух коллекций умножает строки, и элементы списка модулей задваиваются (модули
   * × теги). Теги догружает {@link #findAllWithTagsByIdIn}, уроки читаются отдельным запросом по
   * модулям.
   */
  @EntityGraph(attributePaths = {"category", "teacher", "modules", "modules.quiz"})
  Optional<Course> findDetailsById(Long id);

  /**
   * Догружает теги страницы курсов одним запросом: результат не нужен, коллекции инициализируются у
   * тех же управляемых экземпляров. Постраничный запрос с join fetch коллекции запрещён.
   */
  @Query("select distinct c from Course c left join fetch c.tags where c.id in :ids")
  List<Course> findAllWithTagsByIdIn(@Param("ids") Collection<Long> ids);

  boolean existsByCategoryId(Long categoryId);

  boolean existsByTeacherId(Long teacherId);
}
