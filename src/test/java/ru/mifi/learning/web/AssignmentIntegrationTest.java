package ru.mifi.learning.web;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.AssignmentRepository;
import ru.mifi.learning.support.TestData;

/**
 * Общие данные тестов заданий: курс преподавателя {@code teacher} с одним уроком и одним заданием,
 * на курс записан {@code student}, {@code outsider} не записан никуда.
 */
abstract class AssignmentIntegrationTest extends CourseContentIntegrationTest {

  @Autowired protected AssignmentRepository assignmentRepository;

  protected Course course;
  protected Long lessonId;
  protected Long assignmentId;
  protected User outsider;

  @BeforeEach
  void setUpAssignment() {
    course = courseWithLesson(teacher);
    enroll(student, course);
    outsider = saveUser(Role.STUDENT);
    Assignment assignment = assignmentRepository.findAll().get(0);
    assignmentId = assignment.getId();
    lessonId = lessonRepository.findAll().get(0).getId();
  }

  protected void setDueDate(Long id, Instant dueDate) {
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status -> assignmentRepository.findById(id).orElseThrow().setDueDate(dueDate));
  }

  /** Решение, сохранённое мимо API, чтобы подготовить данные для проверки чтения и удаления. */
  protected Submission saveSubmission(Long forAssignmentId, User author) {
    return new TransactionTemplate(transactionManager)
        .execute(
            status ->
                submissionRepository.save(
                    TestData.submission(
                        assignmentRepository.getReferenceById(forAssignmentId), author)));
  }

  /** Студент, записанный на курс {@link #course}. */
  protected User enrolledStudent() {
    User user = saveUser(Role.STUDENT);
    enroll(user, course);
    return user;
  }
}
