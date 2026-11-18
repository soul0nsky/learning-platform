package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.TagRequest;
import ru.mifi.learning.dto.TagResponse;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.mapper.TagMapper;
import ru.mifi.learning.repository.TagRepository;
import ru.mifi.learning.service.TagService;

@Slf4j
@Service
@RequiredArgsConstructor
public class TagServiceImpl implements TagService {

  private final TagRepository tagRepository;
  private final TagMapper tagMapper;

  @Override
  @Transactional(readOnly = true)
  public TagResponse get(Long id) {
    return tagMapper.toResponse(findOrThrow(tagRepository, id, "Tag"));
  }

  @Override
  @Transactional(readOnly = true)
  public List<TagResponse> list() {
    return tagRepository.findAll(Sort.by("name")).stream().map(tagMapper::toResponse).toList();
  }

  @Override
  @Transactional
  public TagResponse create(TagRequest request) {
    String name = request.name().trim();
    if (tagRepository.existsByNameIgnoreCase(name)) {
      throw new ConflictException("NAME_TAKEN", "Тег «" + name + "» уже существует");
    }
    Tag tag = tagRepository.save(new Tag(name));
    log.info("tag created id={}", tag.getId());
    return tagMapper.toResponse(tag);
  }

  @Override
  @Transactional
  public void delete(Long id) {
    Tag tag = findOrThrow(tagRepository, id, "Tag");
    tagRepository.detachFromCourses(id);
    tagRepository.delete(tag);
    log.info("tag deleted id={}", id);
  }
}
