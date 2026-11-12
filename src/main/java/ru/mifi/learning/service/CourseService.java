package ru.mifi.learning.service;

import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.CourseCreateRequest;
import ru.mifi.learning.dto.CourseDetails;
import ru.mifi.learning.dto.CourseSummary;
import ru.mifi.learning.dto.CourseTagsRequest;
import ru.mifi.learning.dto.CourseTagsResponse;
import ru.mifi.learning.dto.CourseUpdateRequest;
import ru.mifi.learning.dto.PageResponse;

public interface CourseService {

  /** Страница каталога; пустой фильтр не ограничивает выборку. */
  PageResponse<CourseSummary> list(
      Long categoryId, String tag, Long teacherId, String query, Pageable pageable);

  /** Курс со структурой: модули, уроки и тест модуля. */
  CourseDetails getDetails(Long id);

  /**
   * Преподаватель создаёт курс себе, администратор указывает {@code teacherId} (роль TEACHER, иначе
   * 422 {@code NOT_A_TEACHER}).
   */
  CourseDetails create(CourseCreateRequest request);

  /** Версия из запроса должна совпасть с текущей, иначе 409 {@code STALE_VERSION}. */
  CourseDetails update(Long id, CourseUpdateRequest request);

  /** Курс с записями, решениями, попытками или отзывами не удаляется: 409. */
  void delete(Long id);

  CourseTagsResponse replaceTags(Long id, CourseTagsRequest request);
}
