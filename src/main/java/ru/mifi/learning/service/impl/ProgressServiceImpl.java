package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.dto.ProgressPercent;
import ru.mifi.learning.dto.ProgressResponse;
import ru.mifi.learning.entity.Certificate;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.LessonProgress;
import ru.mifi.learning.event.CertificateIssuedEvent;
import ru.mifi.learning.exception.BusinessRuleException;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.ForbiddenActionException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.mapper.CertificateMapper;
import ru.mifi.learning.repository.CertificateRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.LessonProgressRepository;
import ru.mifi.learning.repository.LessonRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;
import ru.mifi.learning.service.ProgressService;

@Slf4j
@Service
@RequiredArgsConstructor
public class ProgressServiceImpl implements ProgressService {

  /** Итоговая оценка, если у студента нет ни одной попытки тестов курса. */
  private static final int DEFAULT_FINAL_SCORE = 100;

  private final EnrollmentRepository enrollmentRepository;
  private final LessonRepository lessonRepository;
  private final LessonProgressRepository progressRepository;
  private final CertificateRepository certificateRepository;
  private final QuizSubmissionRepository quizSubmissionRepository;
  private final UserRepository userRepository;
  private final CertificateMapper certificateMapper;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;
  private final ApplicationEventPublisher eventPublisher;

  @Override
  @Transactional
  public ProgressResponse completeLesson(Long enrollmentId, Long lessonId) {
    Enrollment enrollment = findOrThrow(enrollmentRepository, enrollmentId, "Enrollment");
    if (!currentUser.id().equals(enrollment.getStudent().getId())) {
      throw new ForbiddenActionException("NOT_ENROLLED", "Запись принадлежит другому студенту");
    }
    Long courseId = enrollment.getCourse().getId();
    Lesson lesson = findOrThrow(lessonRepository, lessonId, "Lesson");
    if (!progressRepository.lessonBelongsToCourse(lessonId, courseId)) {
      throw new BusinessRuleException(
          "LESSON_NOT_IN_COURSE", "Урок " + lessonId + " не относится к курсу этой записи");
    }
    // Повтор не ошибка (PUT идемпотентен); ограничение БД страхует от гонки двух запросов
    if (!progressRepository.existsByEnrollmentIdAndLessonId(enrollmentId, lessonId)) {
      progressRepository.saveAndFlush(new LessonProgress(enrollment, lesson, Instant.now()));
      log.info("lesson completed enrollment={} lesson={}", enrollmentId, lessonId);
    }
    return progressOf(enrollmentId, courseId);
  }

  @Override
  @Transactional
  public CertificateResponse issueCertificate(Long enrollmentId) {
    Enrollment enrollment =
        enrollmentRepository
            .findWithCourseById(enrollmentId)
            .orElseThrow(() -> new NotFoundException("Enrollment", enrollmentId));
    Course course = enrollment.getCourse();
    accessPolicy.requireCourseTeacherOrAdmin(course);
    if (enrollment.getStatus() == EnrollmentStatus.COMPLETED) {
      throw new ConflictException("ALREADY_COMPLETED", "Запись уже завершена, сертификат выдан");
    }
    requireCourseFinished(enrollmentId, course.getId());
    Long studentId = enrollment.getStudent().getId();
    Instant now = Instant.now();
    enrollment.complete(now);
    Certificate certificate =
        certificateRepository.saveAndFlush(
            new Certificate(
                enrollment, UUID.randomUUID(), now, finalScore(studentId, course.getId())));
    eventPublisher.publishEvent(
        new CertificateIssuedEvent(
            certificate.getId(),
            studentId,
            course.getId(),
            course.getTitle(),
            certificate.getCode()));
    log.info("certificate issued enrollment={} code={}", enrollmentId, certificate.getCode());
    return certificateMapper.toResponse(certificate);
  }

  @Override
  @Transactional(readOnly = true)
  public List<CertificateResponse> certificatesOf(Long studentId) {
    accessPolicy.requireSelfOrAdmin(studentId);
    if (!userRepository.existsById(studentId)) {
      throw new NotFoundException("User", studentId);
    }
    return certificateRepository.findAllByStudentId(studentId);
  }

  /** Курс без уроков не считается пройденным: завершать нечего. */
  private void requireCourseFinished(Long enrollmentId, Long courseId) {
    ProgressResponse progress = progressOf(enrollmentId, courseId);
    if (progress.totalLessons() == 0 || progress.completedLessons() < progress.totalLessons()) {
      throw new ConflictException(
          "COURSE_NOT_FINISHED",
          "Пройдено " + progress.completedLessons() + " из " + progress.totalLessons() + " уроков");
    }
  }

  private ProgressResponse progressOf(Long enrollmentId, Long courseId) {
    long completed = progressRepository.countByEnrollmentId(enrollmentId);
    long total = progressRepository.countLessonsOfCourse(courseId);
    return new ProgressResponse(
        enrollmentId, completed, total, ProgressPercent.of(completed, total));
  }

  private int finalScore(Long studentId, Long courseId) {
    List<Integer> best =
        quizSubmissionRepository.findBestPercentsByStudentAndCourse(studentId, courseId);
    if (best.isEmpty()) {
      return DEFAULT_FINAL_SCORE;
    }
    return (int)
        Math.round(best.stream().mapToInt(Integer::intValue).average().orElse(DEFAULT_FINAL_SCORE));
  }

  @Override
  @Transactional(readOnly = true)
  public CertificateResponse certificateOf(Long enrollmentId) {
    Enrollment enrollment =
        enrollmentRepository
            .findWithCourseById(enrollmentId)
            .orElseThrow(() -> new NotFoundException("Enrollment", enrollmentId));
    if (!enrollment.getStudent().getId().equals(currentUser.id())) {
      accessPolicy.requireCourseTeacherOrAdmin(enrollment.getCourse());
    }
    return certificateRepository
        .findByEnrollmentId(enrollmentId)
        .map(certificateMapper::toResponse)
        .orElseThrow(
            () ->
                NotFoundException.withMessage(
                    "Certificate", "У записи " + enrollmentId + " ещё нет сертификата"));
  }
}
