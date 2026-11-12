package ru.mifi.learning.event;

import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Notification;
import ru.mifi.learning.entity.NotificationType;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.repository.AssignmentRepository;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.NotificationRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.repository.UserRepository;

/**
 * Единственное место, где создаются уведомления. Обработчики синхронные и работают в транзакции
 * издателя: откат бизнес-операции откатывает и уведомление.
 *
 * <p>В событиях только идентификаторы, поэтому текст собирается по сущностям, которые издатель уже
 * загрузил в эту же транзакцию, и до базы запросы обычно не доходят.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationListener {

  private final NotificationRepository notificationRepository;
  private final UserRepository userRepository;
  private final CourseRepository courseRepository;
  private final AssignmentRepository assignmentRepository;
  private final SubmissionRepository submissionRepository;
  private final QuizSubmissionRepository quizSubmissionRepository;

  @EventListener
  @Transactional
  public void onStudentEnrolled(StudentEnrolledEvent event) {
    save(
        event.studentId(),
        NotificationType.ENROLLED,
        "Вы записаны на курс «" + event.courseTitle() + "»");
  }

  @EventListener
  @Transactional
  public void onAssignmentCreated(AssignmentCreatedEvent event) {
    List<Long> studentIds = notificationRepository.findStudentIdsByCourseId(event.courseId());
    if (studentIds.isEmpty()) {
      return;
    }
    Assignment assignment =
        assignmentRepository
            .findById(event.assignmentId())
            .orElseThrow(() -> new NotFoundException("Assignment", event.assignmentId()));
    String courseTitle =
        courseRepository
            .findById(event.courseId())
            .orElseThrow(() -> new NotFoundException("Course", event.courseId()))
            .getTitle();
    String message = "В курсе «" + courseTitle + "» новое задание «" + assignment.getTitle() + "»";
    List<Notification> notifications =
        studentIds.stream()
            .map(
                id ->
                    new Notification(
                        userRepository.getReferenceById(id),
                        NotificationType.ASSIGNMENT_CREATED,
                        message))
            .toList();
    notificationRepository.saveAll(notifications);
    log.info(
        "notifications created type=ASSIGNMENT_CREATED course={} count={}",
        event.courseId(),
        notifications.size());
  }

  @EventListener
  @Transactional
  public void onSubmissionGraded(SubmissionGradedEvent event) {
    Submission submission =
        submissionRepository
            .findById(event.submissionId())
            .orElseThrow(() -> new NotFoundException("Submission", event.submissionId()));
    Assignment assignment = submission.getAssignment();
    save(
        event.studentId(),
        NotificationType.SUBMISSION_GRADED,
        "Решение задания «"
            + assignment.getTitle()
            + "» оценено: "
            + submission.getScore()
            + " из "
            + assignment.getMaxScore());
  }

  @EventListener
  @Transactional
  public void onQuizPassed(QuizPassedEvent event) {
    QuizSubmission attempt =
        quizSubmissionRepository
            .findById(event.submissionId())
            .orElseThrow(() -> new NotFoundException("QuizSubmission", event.submissionId()));
    save(
        event.studentId(),
        NotificationType.QUIZ_PASSED,
        "Тест «" + attempt.getQuiz().getTitle() + "» пройден: " + attempt.getPercent() + "%");
  }

  @EventListener
  @Transactional
  public void onCertificateIssued(CertificateIssuedEvent event) {
    save(
        event.studentId(),
        NotificationType.CERTIFICATE_ISSUED,
        "Выдан сертификат за курс «" + event.courseTitle() + "», код " + event.code());
  }

  private void save(Long studentId, NotificationType type, String message) {
    User recipient = userRepository.getReferenceById(studentId);
    notificationRepository.save(new Notification(recipient, type, message));
    log.info("notification created type={} recipient={}", type, studentId);
  }
}
