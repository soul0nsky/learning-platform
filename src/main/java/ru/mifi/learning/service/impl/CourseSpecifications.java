package ru.mifi.learning.service.impl;

import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;
import ru.mifi.learning.entity.Course;

/** Условия фильтра каталога курсов; пустые параметры в выборку не попадают. */
final class CourseSpecifications {

  private static final char ESCAPE = '\\';

  private CourseSpecifications() {}

  static Specification<Course> filter(Long categoryId, String tag, Long teacherId, String query) {
    return (root, criteria, builder) -> {
      List<Predicate> predicates = new ArrayList<>();
      if (categoryId != null) {
        predicates.add(builder.equal(root.get("category").get("id"), categoryId));
      }
      if (teacherId != null) {
        predicates.add(builder.equal(root.get("teacher").get("id"), teacherId));
      }
      if (tag != null && !tag.isBlank()) {
        // Имя тега уникально, поэтому соединение не размножает строки курса.
        predicates.add(
            builder.equal(
                builder.lower(root.join("tags", JoinType.INNER).get("name")),
                tag.trim().toLowerCase(Locale.ROOT)));
      }
      if (query != null && !query.isBlank()) {
        String pattern = "%" + escape(query.trim().toLowerCase(Locale.ROOT)) + "%";
        predicates.add(builder.like(builder.lower(root.get("title")), pattern, ESCAPE));
      }
      return builder.and(predicates.toArray(Predicate[]::new));
    };
  }

  private static String escape(String text) {
    return text.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
