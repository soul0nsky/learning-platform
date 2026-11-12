package ru.mifi.learning.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.repository.AssignmentRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;

/** Общие для заданий и решений поиск задания с курсом и правило «кто может читать». */
@Component
@RequiredArgsConstructor
class AssignmentAccess {

  private final AssignmentRepository assignmentRepository;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;

  Assignment findWithCourse(Long assignmentId) {
    return assignmentRepository
        .findWithCourseById(assignmentId)
        .orElseThrow(() -> new NotFoundException("Assignment", assignmentId));
  }

  Course courseOf(Assignment assignment) {
    return assignment.getLesson().getModule().getCourse();
  }

  /** Администратору можно всегда, преподавателю на своём курсе, студенту, записанному на курс. */
  void requireReader(Course course) {
    switch (currentUser.role()) {
      case ADMIN -> {}
      case TEACHER -> accessPolicy.requireCourseTeacherOrAdmin(course);
      case STUDENT -> accessPolicy.requireEnrolled(course);
    }
  }
}
