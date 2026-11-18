package ru.mifi.learning.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.Tag;

public interface TagRepository extends JpaRepository<Tag, Long> {

  Optional<Tag> findByName(String name);

  List<Tag> findByNameIn(Collection<String> names);

  boolean existsByNameIgnoreCase(String name);

  /**
   * Снимает тег со всех курсов. Тег лежит на обратной стороне связи, и при его удалении Hibernate
   * строки {@code course_tag} не чистит; грузить ради этого все курсы тега в память не нужно.
   */
  @Modifying(flushAutomatically = true)
  @Query(value = "delete from course_tag where tag_id = :tagId", nativeQuery = true)
  void detachFromCourses(@Param("tagId") Long tagId);
}
