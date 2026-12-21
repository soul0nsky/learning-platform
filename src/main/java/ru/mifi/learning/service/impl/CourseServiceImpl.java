package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.CourseCreateRequest;
import ru.mifi.learning.dto.CourseDetails;
import ru.mifi.learning.dto.CourseSummary;
import ru.mifi.learning.dto.CourseTagsRequest;
import ru.mifi.learning.dto.CourseTagsResponse;
import ru.mifi.learning.dto.CourseUpdateRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.BusinessRuleException;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.CourseMapper;
import ru.mifi.learning.repository.CategoryRepository;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.LessonRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.CourseService;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseServiceImpl implements CourseService {

  private final CourseRepository courseRepository;
  private final LessonRepository lessonRepository;
  private final CategoryRepository categoryRepository;
  private final CourseReferenceResolver references;
  private final CourseDeletionGuard deletionGuard;
  private final CourseMapper courseMapper;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;

  @Override
  @Transactional(readOnly = true)
  public PageResponse<CourseSummary> list(
      Long categoryId, String tag, Long teacherId, String query, Pageable pageable) {
    Page<Course> page =
        courseRepository.findAll(
            CourseSpecifications.filter(categoryId, tag, teacherId, query), pageable);
    if (page.hasContent()) {
      courseRepository.findAllWithTagsByIdIn(page.map(Course::getId).getContent());
    }
    return PageResponse.of(page.map(courseMapper::toSummary));
  }

  @Override
  @Transactional(readOnly = true)
  public CourseDetails getDetails(Long id) {
    return loadDetails(id);
  }

  @Override
  @Transactional
  public CourseDetails create(CourseCreateRequest request) {
    User teacher = resolveTeacherForCreate(request.teacherId());
    Category category = findOrThrow(categoryRepository, request.categoryId(), "Category");
    Course course = new Course(request.title().trim(), category, teacher);
    course.setDescription(request.description());
    course.setDurationWeeks(request.durationWeeks());
    course.setStartDate(request.startDate());
    references.findTags(request.tagIds()).forEach(course::addTag);
    courseRepository.save(course);
    log.info("course created id={} teacher={}", course.getId(), teacher.getId());
    return loadDetails(course.getId());
  }

  @Override
  @Transactional
  public CourseDetails update(Long id, CourseUpdateRequest request) {
    Course course = findOrThrow(courseRepository, id, "Course");
    accessPolicy.requireCourseTeacherOrAdmin(course);
    // Hibernate берёт версию из снимка загрузки и присвоенную вручную игнорирует, поэтому версия
    // сравнивается здесь.
    if (!request.version().equals(course.getVersion())) {
      throw new ConflictException(
          "STALE_VERSION", "Курс изменён другим пользователем: загрузите его заново");
    }
    applyChanges(course, request);
    courseRepository.flush();
    log.info("course updated id={}", id);
    return loadDetails(id);
  }

  @Override
  @Transactional
  public void delete(Long id) {
    Course course = findOrThrow(courseRepository, id, "Course");
    accessPolicy.requireCourseTeacherOrAdmin(course);
    deletionGuard.requireCourseWithoutLearningData(id);
    courseRepository.delete(course);
    log.info("course deleted id={}", id);
  }

  @Override
  @Transactional
  public CourseTagsResponse replaceTags(Long id, CourseTagsRequest request) {
    Course course = findOrThrow(courseRepository, id, "Course");
    accessPolicy.requireCourseTeacherOrAdmin(course);
    List<Tag> wanted = references.findTags(request.tagIds());
    new HashSet<>(course.getTags())
        .stream().filter(tag -> !wanted.contains(tag)).forEach(course::removeTag);
    wanted.forEach(course::addTag);
    log.info("course tags replaced id={} count={}", id, wanted.size());
    return new CourseTagsResponse(wanted.stream().map(Tag::getId).sorted().toList());
  }

  private void applyChanges(Course course, CourseUpdateRequest request) {
    if (request.title() != null) {
      course.setTitle(request.title().trim());
    }
    if (request.description() != null) {
      course.setDescription(request.description());
    }
    if (request.durationWeeks() != null) {
      course.setDurationWeeks(request.durationWeeks());
    }
    if (request.startDate() != null) {
      course.setStartDate(request.startDate());
    }
    if (request.categoryId() != null) {
      course.setCategory(findOrThrow(categoryRepository, request.categoryId(), "Category"));
    }
    if (request.teacherId() != null) {
      course.setTeacher(references.requireTeacher(request.teacherId()));
    }
  }

  private CourseDetails loadDetails(Long id) {
    Course course =
        courseRepository.findDetailsById(id).orElseThrow(() -> new NotFoundException("Course", id));
    // Теги грузятся в тот же экземпляр отдельным запросом: в одном графе с модулями они задвоили бы
    // список модулей.
    courseRepository.findAllWithTagsByIdIn(List.of(id));
    List<Long> moduleIds = course.getModules().stream().map(CourseModule::getId).toList();
    // Без модулей уроки не запрашиваются: пустой IN ничего не вернёт, а часть диалектов на нём
    // падает.
    Map<Long, List<Lesson>> lessonsByModule =
        moduleIds.isEmpty()
            ? Map.of()
            : lessonRepository.findByModuleIdInOrderByOrderIndexAscIdAsc(moduleIds).stream()
                .collect(Collectors.groupingBy(lesson -> lesson.getModule().getId()));
    return courseMapper.toDetails(course, lessonsByModule);
  }

  private User resolveTeacherForCreate(Long requestedTeacherId) {
    if (currentUser.role() == Role.ADMIN) {
      if (requestedTeacherId == null) {
        throw new BusinessRuleException(
            "TEACHER_ID_REQUIRED", "Администратор должен указать преподавателя курса");
      }
      return references.requireTeacher(requestedTeacherId);
    }
    if (requestedTeacherId != null && !requestedTeacherId.equals(currentUser.id())) {
      throw new AccessDeniedException("Преподаватель создаёт курсы только себе");
    }
    return references.requireTeacher(currentUser.id());
  }
}
