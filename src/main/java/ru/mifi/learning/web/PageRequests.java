package ru.mifi.learning.web;

import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import ru.mifi.learning.exception.BusinessRuleException;

/** Разбор параметра {@code sort=поле,направление} с белым списком полей. */
final class PageRequests {

  private PageRequests() {}

  static Pageable of(int page, int size, String sort, Set<String> allowedFields) {
    String[] parts = sort.split(",", 2);
    String field = parts[0].trim();
    if (!allowedFields.contains(field)) {
      throw new BusinessRuleException(
          "BAD_PARAMETER", "Сортировка по полю «" + field + "» недоступна: " + allowedFields);
    }
    String direction = parts.length > 1 ? parts[1].trim() : "asc";
    if (!direction.equalsIgnoreCase("asc") && !direction.equalsIgnoreCase("desc")) {
      throw new BusinessRuleException("BAD_PARAMETER", "Направление сортировки: asc или desc");
    }
    Sort.Direction sortDirection = Sort.Direction.fromString(direction);
    Sort order = Sort.by(sortDirection, field);
    // id во вторичном ключе делает порядок стабильным при равных значениях.
    return PageRequest.of(page, size, field.equals("id") ? order : order.and(Sort.by("id")));
  }
}
