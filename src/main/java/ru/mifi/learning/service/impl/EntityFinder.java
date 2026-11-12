package ru.mifi.learning.service.impl;

import org.springframework.data.repository.CrudRepository;
import ru.mifi.learning.exception.NotFoundException;

/** Найти сущность по id или ответить 404. */
public final class EntityFinder {

  private EntityFinder() {}

  /**
   * @param entityName имя сущности для сообщения и кода ошибки (например, {@code "Course"} даёт
   *     {@code COURSE_NOT_FOUND})
   */
  public static <T> T findOrThrow(CrudRepository<T, Long> repository, Long id, String entityName) {
    return repository.findById(id).orElseThrow(() -> new NotFoundException(entityName, id));
  }
}
