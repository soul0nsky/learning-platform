package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.GradeRequest;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.SubmissionResponse;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.SubmissionStatus;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.SubmissionGradedEvent;
import ru.mifi.learning.exception.BusinessRuleException;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.AssignmentMapper;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.SubmissionService;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubmissionServiceImpl implements SubmissionService {

  private final SubmissionRepository submissionRepository;
  private final UserRepository userRepository;
  private final AssignmentAccess access;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;
  private final AssignmentMapper mapper;
  private final ApplicationEventPublisher events;

  @Override
  @Transactional
  public SubmissionResponse submit(Long assignmentId, String content) {
    Assignment assignment = access.findWithCourse(assignmentId);
    accessPolicy.requireEnrolled(access.courseOf(assignment));
    Long studentId = currentUser.id();
    if (submissionRepository.existsByAssignmentIdAndStudentId(assignmentId, studentId)) {
      throw new ConflictException(
          "ALREADY_SUBMITTED", "Решение задания " + assignmentId + " уже отправлено");
    }
    User student = findOrThrow(userRepository, studentId, "User");
    Instant submittedAt = Instant.now();
    boolean late = assignment.getDueDate() != null && submittedAt.isAfter(assignment.getDueDate());
    // saveAndFlush сразу отправляет INSERT: дубль из гонки падает на ограничении в этом методе.
    Submission submission =
        submissionRepository.saveAndFlush(
            new Submission(assignment, student, content, submittedAt, late));
    log.info(
        "submission created id={} assignment={} student={} late={}",
        submission.getId(),
        assignmentId,
        studentId,
        late);
    return mapper.toResponse(submission);
  }

  @Override
  @Transactional
  public SubmissionResponse grade(Long submissionId, GradeRequest request) {
    Submission submission =
        submissionRepository
            .findWithCourseById(submissionId)
            .orElseThrow(() -> new NotFoundException("Submission", submissionId));
    Assignment assignment = submission.getAssignment();
    accessPolicy.requireCourseTeacherOrAdmin(access.courseOf(assignment));
    if (request.score() > assignment.getMaxScore()) {
      throw new BusinessRuleException(
          "SCORE_OUT_OF_RANGE",
          "Оценка " + request.score() + " больше максимума задания: " + assignment.getMaxScore());
    }
    submission.grade(request.score(), request.feedback(), Instant.now());
    events.publishEvent(new SubmissionGradedEvent(submissionId, submission.getStudent().getId()));
    log.info("submission graded id={} score={}", submissionId, request.score());
    return mapper.toResponse(submission);
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<SubmissionResponse> submissionsOf(
      Long assignmentId, SubmissionStatus status, Pageable pageable) {
    Assignment assignment = access.findWithCourse(assignmentId);
    accessPolicy.requireCourseTeacherOrAdmin(access.courseOf(assignment));
    Page<Submission> page =
        status == null
            ? submissionRepository.findByAssignmentId(assignmentId, pageable)
            : submissionRepository.findByAssignmentIdAndStatus(assignmentId, status, pageable);
    return PageResponse.of(page.map(mapper::toResponse));
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<SubmissionResponse> mySubmissions(Long userId, Pageable pageable) {
    accessPolicy.requireSelfOrAdmin(userId);
    // Пользователь загружается первым, и строки страницы берут того же студента из контекста.
    findOrThrow(userRepository, userId, "User");
    Page<Submission> page = submissionRepository.findByStudentId(userId, pageable);
    return PageResponse.of(page.map(mapper::toResponse));
  }

  @Override
  @Transactional(readOnly = true)
  public SubmissionResponse get(Long submissionId) {
    Submission submission =
        submissionRepository
            .findWithCourseById(submissionId)
            .orElseThrow(() -> new NotFoundException("Submission", submissionId));
    if (!submission.getStudent().getId().equals(currentUser.id())) {
      accessPolicy.requireCourseTeacherOrAdmin(access.courseOf(submission.getAssignment()));
    }
    return mapper.toResponse(submission);
  }
}
