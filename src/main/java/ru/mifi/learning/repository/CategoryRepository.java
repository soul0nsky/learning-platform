package ru.mifi.learning.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Category;

public interface CategoryRepository extends JpaRepository<Category, Long> {

  boolean existsByName(String name);

  /** Занято ли имя другой категорией: при переименовании своё же имя конфликтом не считается. */
  boolean existsByNameAndIdNot(String name, Long id);
}
