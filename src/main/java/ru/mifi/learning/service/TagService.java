package ru.mifi.learning.service;

import java.util.List;
import ru.mifi.learning.dto.TagRequest;
import ru.mifi.learning.dto.TagResponse;

public interface TagService {

  List<TagResponse> list();

  TagResponse create(TagRequest request);

  /** Тег снимается со всех курсов и удаляется. */
  void delete(Long id);
}
