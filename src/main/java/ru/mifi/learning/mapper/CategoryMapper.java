package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import ru.mifi.learning.dto.CategoryResponse;
import ru.mifi.learning.entity.Category;

@Mapper(componentModel = "spring")
public interface CategoryMapper {

  CategoryResponse toResponse(Category category);
}
