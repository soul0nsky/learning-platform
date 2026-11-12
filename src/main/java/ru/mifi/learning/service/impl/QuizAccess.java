package ru.mifi.learning.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.repository.CourseModuleRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.security.CurrentUser;

/**
 * Общие для тестов, вопросов и попыток: поиск теста вместе с модулем и курсом (в тесте нет обратной
 * ссылки на модуль), права и блокировка правок после первой попытки.
 */
@Component
@RequiredArgsConstructor
class QuizAccess {

  private final CourseModuleRepository moduleRepository;
  private final QuizSubmissionRepository submissionRepository;
  private final AccessPolicy accessPolicy;
  private final CurrentUser currentUser;
  private final AssignmentAccess readers;

  /** Модуль теста; его курс и сам тест уже загружены. */
  CourseModule moduleOfQuiz(Long quizId) {
    return moduleRepository
        .findWithCourseAndQuizByQuizId(quizId)
        .orElseThrow(() -> new NotFoundException("Quiz", quizId));
  }

  /** То же для автора: преподаватель этого курса или администратор. */
  CourseModule moduleOfQuizForAuthor(Long quizId) {
    CourseModule module = moduleOfQuiz(quizId);
    accessPolicy.requireCourseTeacherOrAdmin(module.getCourse());
    return module;
  }

  /** Администратор, преподаватель этого курса или записанный на курс студент. */
  void requireReader(CourseModule module) {
    readers.requireReader(module.getCourse());
  }

  boolean isStudent() {
    return currentUser.role() == Role.STUDENT;
  }

  void requireUnlocked(Long quizId) {
    if (submissionRepository.existsByQuizId(quizId)) {
      throw new ConflictException(
          "QUIZ_LOCKED", "Тест нельзя менять или удалять: по нему уже есть попытки студентов");
    }
  }
}
