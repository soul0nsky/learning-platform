package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.LessonRequest;
import ru.mifi.learning.dto.LessonResponse;
import ru.mifi.learning.dto.LessonUpdateRequest;
import ru.mifi.learning.dto.ModuleRequest;
import ru.mifi.learning.dto.ModuleResponse;
import ru.mifi.learning.dto.ModuleUpdateRequest;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.CourseMapper;
import ru.mifi.learning.repository.CourseModuleRepository;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.LessonRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.service.CourseContentService;

@Slf4j
@Service
@RequiredArgsConstructor
public class CourseContentServiceImpl implements CourseContentService {

  private final CourseRepository courseRepository;
  private final CourseModuleRepository moduleRepository;
  private final LessonRepository lessonRepository;
  private final CourseDeletionGuard deletionGuard;
  private final CourseMapper courseMapper;
  private final AccessPolicy accessPolicy;

  @Override
  @Transactional
  public ModuleResponse addModule(Long courseId, ModuleRequest request) {
    Course course = findOrThrow(courseRepository, courseId, "Course");
    accessPolicy.requireCourseTeacherOrAdmin(course);
    int orderIndex =
        request.orderIndex() != null
            ? request.orderIndex()
            : moduleRepository.nextOrderIndex(courseId);
    CourseModule module = new CourseModule(request.title().trim(), orderIndex);
    module.setDescription(request.description());
    course.addModule(module);
    moduleRepository.save(module);
    log.info("module created id={} course={}", module.getId(), courseId);
    return courseMapper.toModuleResponse(module);
  }

  @Override
  @Transactional
  public ModuleResponse updateModule(Long moduleId, ModuleUpdateRequest request) {
    CourseModule module = findModule(moduleId);
    accessPolicy.requireCourseTeacherOrAdmin(module.getCourse());
    if (request.title() != null) {
      module.setTitle(request.title().trim());
    }
    if (request.description() != null) {
      module.setDescription(request.description());
    }
    if (request.orderIndex() != null) {
      module.setOrderIndex(request.orderIndex());
    }
    log.info("module updated id={}", moduleId);
    return courseMapper.toModuleResponse(module);
  }

  @Override
  @Transactional
  public void deleteModule(Long moduleId) {
    CourseModule module = findModule(moduleId);
    accessPolicy.requireCourseTeacherOrAdmin(module.getCourse());
    deletionGuard.requireModuleWithoutLearningData(moduleId);
    moduleRepository.delete(module);
    log.info("module deleted id={}", moduleId);
  }

  @Override
  @Transactional
  public LessonResponse addLesson(Long moduleId, LessonRequest request) {
    CourseModule module = findModule(moduleId);
    accessPolicy.requireCourseTeacherOrAdmin(module.getCourse());
    int orderIndex =
        request.orderIndex() != null
            ? request.orderIndex()
            : lessonRepository.nextOrderIndex(moduleId);
    Lesson lesson = new Lesson(request.title().trim(), orderIndex);
    lesson.setContent(request.content());
    lesson.setVideoUrl(request.videoUrl());
    module.addLesson(lesson);
    lessonRepository.save(lesson);
    log.info("lesson created id={} module={}", lesson.getId(), moduleId);
    return courseMapper.toLessonResponse(lesson);
  }

  @Override
  @Transactional(readOnly = true)
  public ModuleResponse getModule(Long moduleId) {
    return courseMapper.toModuleResponse(findModule(moduleId));
  }

  @Override
  @Transactional(readOnly = true)
  public LessonResponse getLesson(Long lessonId) {
    return courseMapper.toLessonResponse(findLesson(lessonId));
  }

  @Override
  @Transactional
  public LessonResponse updateLesson(Long lessonId, LessonUpdateRequest request) {
    Lesson lesson = findLesson(lessonId);
    accessPolicy.requireCourseTeacherOrAdmin(lesson.getModule().getCourse());
    if (request.title() != null) {
      lesson.setTitle(request.title().trim());
    }
    if (request.content() != null) {
      lesson.setContent(request.content());
    }
    if (request.videoUrl() != null) {
      lesson.setVideoUrl(request.videoUrl());
    }
    if (request.orderIndex() != null) {
      lesson.setOrderIndex(request.orderIndex());
    }
    log.info("lesson updated id={}", lessonId);
    return courseMapper.toLessonResponse(lesson);
  }

  @Override
  @Transactional
  public void deleteLesson(Long lessonId) {
    Lesson lesson = findLesson(lessonId);
    accessPolicy.requireCourseTeacherOrAdmin(lesson.getModule().getCourse());
    deletionGuard.requireLessonWithoutLearningData(lessonId);
    lessonRepository.delete(lesson);
    log.info("lesson deleted id={}", lessonId);
  }

  private CourseModule findModule(Long id) {
    return moduleRepository
        .findWithCourseById(id)
        .orElseThrow(() -> new NotFoundException("Module", id));
  }

  private Lesson findLesson(Long id) {
    return lessonRepository
        .findWithCourseById(id)
        .orElseThrow(() -> new NotFoundException("Lesson", id));
  }
}
