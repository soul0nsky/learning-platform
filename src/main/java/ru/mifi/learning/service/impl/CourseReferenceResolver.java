package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.exception.UnprocessableException;
import ru.mifi.learning.repository.TagRepository;
import ru.mifi.learning.repository.UserRepository;

/**
 * Поиск преподавателя и тегов по идентификаторам из запроса: нет записи даёт 404, неподходящая роль
 * 422.
 */
@Component
@RequiredArgsConstructor
class CourseReferenceResolver {

  private final UserRepository userRepository;
  private final TagRepository tagRepository;

  User requireTeacher(Long userId) {
    User user = findOrThrow(userRepository, userId, "User");
    if (user.getRole() != Role.TEACHER) {
      throw new UnprocessableException(
          "NOT_A_TEACHER", "Пользователь " + userId + " не имеет роли TEACHER");
    }
    return user;
  }

  List<Tag> findTags(Collection<Long> tagIds) {
    if (tagIds == null || tagIds.isEmpty()) {
      return List.of();
    }
    Set<Long> requested = new HashSet<>(tagIds);
    List<Tag> tags = tagRepository.findAllById(requested);
    Set<Long> found = tags.stream().map(Tag::getId).collect(Collectors.toSet());
    requested.removeAll(found);
    if (!requested.isEmpty()) {
      throw new NotFoundException("Tag", requested.iterator().next());
    }
    return tags;
  }
}
