package ru.mifi.learning.mapper;

import org.mapstruct.Mapper;
import ru.mifi.learning.dto.TagResponse;
import ru.mifi.learning.entity.Tag;

@Mapper(componentModel = "spring")
public interface TagMapper {

  TagResponse toResponse(Tag tag);
}
