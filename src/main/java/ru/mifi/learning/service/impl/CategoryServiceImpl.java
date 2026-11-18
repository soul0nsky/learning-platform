package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.CategoryRequest;
import ru.mifi.learning.dto.CategoryResponse;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.mapper.CategoryMapper;
import ru.mifi.learning.repository.CategoryRepository;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.service.CategoryService;

@Slf4j
@Service
@RequiredArgsConstructor
public class CategoryServiceImpl implements CategoryService {

  private final CategoryRepository categoryRepository;
  private final CourseRepository courseRepository;
  private final CategoryMapper categoryMapper;

  @Override
  @Transactional(readOnly = true)
  public CategoryResponse get(Long id) {
    return categoryMapper.toResponse(findOrThrow(categoryRepository, id, "Category"));
  }

  @Override
  @Transactional(readOnly = true)
  public List<CategoryResponse> list() {
    return categoryRepository.findAll(Sort.by("name")).stream()
        .map(categoryMapper::toResponse)
        .toList();
  }

  @Override
  @Transactional
  public CategoryResponse create(CategoryRequest request) {
    String name = request.name().trim();
    if (categoryRepository.existsByNameIgnoreCase(name)) {
      throw nameTaken(name);
    }
    Category category = categoryRepository.save(new Category(name));
    log.info("category created id={}", category.getId());
    return categoryMapper.toResponse(category);
  }

  @Override
  @Transactional
  public CategoryResponse update(Long id, CategoryRequest request) {
    Category category = findOrThrow(categoryRepository, id, "Category");
    String name = request.name().trim();
    if (categoryRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
      throw nameTaken(name);
    }
    category.setName(name);
    log.info("category updated id={}", id);
    return categoryMapper.toResponse(category);
  }

  @Override
  @Transactional
  public void delete(Long id) {
    Category category = findOrThrow(categoryRepository, id, "Category");
    if (courseRepository.existsByCategoryId(id)) {
      throw new ConflictException("CATEGORY_IN_USE", "Категорию нельзя удалить: в ней есть курсы");
    }
    categoryRepository.delete(category);
    log.info("category deleted id={}", id);
  }

  private ConflictException nameTaken(String name) {
    return new ConflictException("NAME_TAKEN", "Категория «" + name + "» уже существует");
  }
}
