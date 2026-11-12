package ru.mifi.learning.service.impl;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.LessonProgressRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.SubmissionRepository;

/**
 * Проверка перед удалением курса, модуля или урока: данные студентов каскадом не удаляются, поэтому
 * при их наличии удаление отклоняется. Ограничения внешних ключей остаются страховкой от гонки.
 */
@Component
@RequiredArgsConstructor
class CourseDeletionGuard {

  private final EnrollmentRepository enrollmentRepository;
  private final SubmissionRepository submissionRepository;
  private final QuizSubmissionRepository quizSubmissionRepository;
  private final CourseReviewRepository reviewRepository;
  private final LessonProgressRepository progressRepository;

  void requireCourseWithoutLearningData(Long courseId) {
    if (enrollmentRepository.existsByCourseId(courseId)
        || submissionRepository.existsByAssignmentLessonModuleCourseId(courseId)
        || quizSubmissionRepository.existsByCourseId(courseId)
        || reviewRepository.existsByCourseId(courseId)) {
      throw new ConflictException(
          "COURSE_HAS_LEARNING_DATA",
          "Курс нельзя удалить: есть записи, решения, попытки тестов или отзывы");
    }
  }

  void requireModuleWithoutLearningData(Long moduleId) {
    if (submissionRepository.existsByAssignmentLessonModuleId(moduleId)
        || quizSubmissionRepository.existsByModuleId(moduleId)
        || progressRepository.existsByLessonModuleId(moduleId)) {
      throw hasLearningData("Модуль");
    }
  }

  void requireLessonWithoutLearningData(Long lessonId) {
    if (submissionRepository.existsByAssignmentLessonId(lessonId)
        || progressRepository.existsByLessonId(lessonId)) {
      throw hasLearningData("Урок");
    }
  }

  private ConflictException hasLearningData(String what) {
    return new ConflictException(
        "HAS_LEARNING_DATA",
        what + " нельзя удалить: по нему есть решения, попытки тестов или прогресс");
  }
}
