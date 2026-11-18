package ru.mifi.learning.service;

import java.util.List;
import ru.mifi.learning.dto.CategoryRequest;
import ru.mifi.learning.dto.CategoryResponse;

public interface CategoryService {

  List<CategoryResponse> list();

  CategoryResponse get(Long id);

  CategoryResponse create(CategoryRequest request);

  CategoryResponse update(Long id, CategoryRequest request);

  /** Категорию с курсами удалить нельзя: 409 {@code CATEGORY_IN_USE}. */
  void delete(Long id);
}
