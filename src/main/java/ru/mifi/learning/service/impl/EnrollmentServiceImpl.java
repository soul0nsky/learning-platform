package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.CourseOfStudent;
import ru.mifi.learning.dto.EnrollmentResponse;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.StudentInCourse;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.StudentEnrolledEvent;
import ru.mifi.learning.exception.BusinessRuleException;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.exception.UnprocessableException;
import ru.mifi.learning.mapper.EnrollmentMapper;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.EnrollmentService;

@Slf4j
@Service
@RequiredArgsConstructor
public class EnrollmentServiceImpl implements EnrollmentService {

  private final EnrollmentRepository enrollmentRepository;
  private final CourseRepository courseRepository;
  private final UserRepository userRepository;
  private final EnrollmentMapper enrollmentMapper;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  @Transactional
  public EnrollmentResponse enrollStudent(Long courseId, Long studentId) {
    Course course = findOrThrow(courseRepository, courseId, "Course");
    Long targetId = resolveTarget(studentId);
    accessPolicy.requireSelfOrAdmin(targetId);
    User student = findOrThrow(userRepository, targetId, "User");
    if (student.getRole() != Role.STUDENT) {
      throw new UnprocessableException(
          "NOT_A_STUDENT", "Записаться на курс может только пользователь с ролью STUDENT");
    }
    if (enrollmentRepository.existsByStudentIdAndCourseId(targetId, courseId)) {
      throw alreadyEnrolled(targetId, courseId);
    }
    // saveAndFlush сразу отправляет INSERT: дубль из гонки падает на ограничении в этом методе.
    Enrollment enrollment =
        enrollmentRepository.saveAndFlush(new Enrollment(student, course, Instant.now()));
    eventPublisher.publishEvent(
        new StudentEnrolledEvent(enrollment.getId(), targetId, courseId, course.getTitle()));
    log.info("enrollment created student={} course={}", targetId, courseId);
    return enrollmentMapper.toResponse(enrollment);
  }

  @Override
  @Transactional(readOnly = true)
  public EnrollmentResponse get(Long courseId, Long studentId) {
    return enrollmentMapper.toResponse(findOwnOrManaged(courseId, studentId));
  }

  @Override
  @Transactional
  public void unenroll(Long courseId, Long studentId) {
    Enrollment enrollment = findOwnOrManaged(courseId, studentId);
    if (enrollment.getStatus() == EnrollmentStatus.COMPLETED) {
      throw new ConflictException(
          "ENROLLMENT_COMPLETED", "Курс уже завершён, отписаться от него нельзя");
    }
    // Прогресс удаляет база (ON DELETE CASCADE), отдельных DELETE по урокам нет.
    enrollmentRepository.delete(enrollment);
    log.info("enrollment deleted student={} course={}", studentId, courseId);
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<StudentInCourse> students(Long courseId, Pageable pageable) {
    Course course = findOrThrow(courseRepository, courseId, "Course");
    accessPolicy.requireCourseTeacherOrAdmin(course);
    return PageResponse.of(enrollmentRepository.findStudentsOfCourse(courseId, pageable));
  }

  @Override
  @Transactional(readOnly = true)
  public PageResponse<CourseOfStudent> coursesOf(
      Long studentId, EnrollmentStatus status, Pageable pageable) {
    accessPolicy.requireSelfOrAdmin(studentId);
    if (!userRepository.existsById(studentId)) {
      throw new NotFoundException("User", studentId);
    }
    List<EnrollmentStatus> statuses =
        status == null ? Arrays.asList(EnrollmentStatus.values()) : List.of(status);
    return PageResponse.of(
        enrollmentRepository.findCoursesOfStudent(studentId, statuses, pageable));
  }

  private Long resolveTarget(Long requestedStudentId) {
    if (requestedStudentId != null) {
      return requestedStudentId;
    }
    if (currentUser.isAdmin()) {
      throw new BusinessRuleException(
          "STUDENT_ID_REQUIRED", "Администратор должен указать studentId в теле запроса");
    }
    return currentUser.id();
  }

  private ConflictException alreadyEnrolled(Long studentId, Long courseId) {
    return new ConflictException(
        "ALREADY_ENROLLED", "Студент " + studentId + " уже записан на курс " + courseId);
  }

  /** Запись по паре курс-студент; чужую запись видят только преподаватель курса и администратор. */
  private Enrollment findOwnOrManaged(Long courseId, Long studentId) {
    Course course = findOrThrow(courseRepository, courseId, "Course");
    if (!currentUser.id().equals(studentId)) {
      accessPolicy.requireCourseTeacherOrAdmin(course);
    }
    Enrollment enrollment =
        enrollmentRepository
            .findByStudentIdAndCourseId(studentId, courseId)
            .orElseThrow(() -> new NotFoundException("Enrollment", studentId + "/" + courseId));
    return enrollment;
  }
}
