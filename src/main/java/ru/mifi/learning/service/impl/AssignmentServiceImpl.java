package ru.mifi.learning.service.impl;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.AssignmentRequest;
import ru.mifi.learning.dto.AssignmentResponse;
import ru.mifi.learning.dto.AssignmentUpdateRequest;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.event.AssignmentCreatedEvent;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.AssignmentMapper;
import ru.mifi.learning.repository.AssignmentRepository;
import ru.mifi.learning.repository.LessonRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.service.AssignmentService;

@Slf4j
@Service
@RequiredArgsConstructor
public class AssignmentServiceImpl implements AssignmentService {

  private static final int DEFAULT_MAX_SCORE = 100;

  private final AssignmentRepository assignmentRepository;
  private final LessonRepository lessonRepository;
  private final SubmissionRepository submissionRepository;
  private final AssignmentAccess access;
  private final AccessPolicy accessPolicy;
  private final AssignmentMapper mapper;
  private final ApplicationEventPublisher events;

  @Override
  @Transactional
  public AssignmentResponse create(Long lessonId, AssignmentRequest request) {
    Lesson lesson =
        lessonRepository
            .findWithCourseById(lessonId)
            .orElseThrow(() -> new NotFoundException("Lesson", lessonId));
    Course course = lesson.getModule().getCourse();
    accessPolicy.requireCourseTeacherOrAdmin(course);
    int maxScore = request.maxScore() != null ? request.maxScore() : DEFAULT_MAX_SCORE;
    Assignment assignment = new Assignment(request.title().trim(), maxScore);
    assignment.setDescription(request.description());
    assignment.setDueDate(request.dueDate());
    lesson.addAssignment(assignment);
    assignmentRepository.save(assignment);
    events.publishEvent(new AssignmentCreatedEvent(assignment.getId(), course.getId()));
    log.info("assignment created id={} lesson={}", assignment.getId(), lessonId);
    return mapper.toResponse(assignment);
  }

  @Override
  @Transactional(readOnly = true)
  public AssignmentResponse get(Long assignmentId) {
    Assignment assignment = access.findWithCourse(assignmentId);
    access.requireReader(access.courseOf(assignment));
    return mapper.toResponse(assignment);
  }

  @Override
  @Transactional(readOnly = true)
  public List<AssignmentResponse> listByLesson(Long lessonId) {
    Lesson lesson =
        lessonRepository
            .findWithCourseById(lessonId)
            .orElseThrow(() -> new NotFoundException("Lesson", lessonId));
    access.requireReader(lesson.getModule().getCourse());
    return assignmentRepository.findByLessonIdOrderByIdAsc(lessonId).stream()
        .map(mapper::toResponse)
        .toList();
  }

  @Override
  @Transactional
  public AssignmentResponse update(Long assignmentId, AssignmentUpdateRequest request) {
    Assignment assignment = access.findWithCourse(assignmentId);
    accessPolicy.requireCourseTeacherOrAdmin(access.courseOf(assignment));
    if (request.title() != null) {
      assignment.setTitle(request.title().trim());
    }
    if (request.description() != null) {
      assignment.setDescription(request.description());
    }
    if (request.dueDate() != null) {
      assignment.setDueDate(request.dueDate());
    }
    if (request.maxScore() != null) {
      requireMaxScoreCoversGrades(assignmentId, request.maxScore());
      assignment.setMaxScore(request.maxScore());
    }
    log.info("assignment updated id={}", assignmentId);
    return mapper.toResponse(assignment);
  }

  @Override
  @Transactional
  public void delete(Long assignmentId) {
    Assignment assignment = access.findWithCourse(assignmentId);
    accessPolicy.requireCourseTeacherOrAdmin(access.courseOf(assignment));
    if (submissionRepository.existsByAssignmentId(assignmentId)) {
      throw new ConflictException(
          "HAS_LEARNING_DATA", "Задание нельзя удалить: по нему есть решения студентов");
    }
    assignmentRepository.delete(assignment);
    log.info("assignment deleted id={}", assignmentId);
  }

  private void requireMaxScoreCoversGrades(Long assignmentId, int maxScore) {
    Integer bestGrade = submissionRepository.findMaxScoreByAssignmentId(assignmentId);
    if (bestGrade != null && bestGrade > maxScore) {
      throw new ConflictException(
          "MAX_SCORE_BELOW_GRADES",
          "Максимум " + maxScore + " меньше уже выставленной оценки " + bestGrade);
    }
  }
}
