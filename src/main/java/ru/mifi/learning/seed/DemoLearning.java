package ru.mifi.learning.seed;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.dto.EnrollmentResponse;
import ru.mifi.learning.dto.GradeRequest;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.ReviewRequest;
import ru.mifi.learning.dto.SubmissionResponse;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.service.EnrollmentService;
import ru.mifi.learning.service.ProgressService;
import ru.mifi.learning.service.QuizAttemptService;
import ru.mifi.learning.service.ReviewService;
import ru.mifi.learning.service.SubmissionService;

/** Шаг 3: записи, решения, попытки теста, прогресс с сертификатом и отзывы. */
@Component
@RequiredArgsConstructor
class DemoLearning {

  private final EnrollmentService enrollmentService;
  private final SubmissionService submissionService;
  private final QuizAttemptService quizAttemptService;
  private final ProgressService progressService;
  private final ReviewService reviewService;
  private final SeedSecurity security;

  void create(DemoAccounts accounts, DemoCourses courses) {
    UserResponse student1 = accounts.student(1);
    UserResponse student2 = accounts.student(2);
    EnrollmentResponse enrollment1 = enroll(student1, courses.hibernateCourseId());
    enroll(student2, courses.hibernateCourseId());
    enroll(accounts.student(3), courses.hibernateCourseId());
    enroll(accounts.student(4), courses.secondCourseId());

    submitWork(accounts, courses);
    takeQuizzes(student1, student2, courses);
    finishCourse(accounts, courses, enrollment1);
    review(student1, courses, new ReviewRequest(5, "Понятный курс, много практики."));
    review(student2, courses, new ReviewRequest(4, "Хороший курс, хотелось бы больше примеров."));
  }

  private EnrollmentResponse enroll(UserResponse student, Long courseId) {
    return security.runAs(student, () -> enrollmentService.enrollStudent(courseId, null));
  }

  /** student1 сдаёт два задания (первое оценит преподаватель), а student2 одно просроченное. */
  private void submitWork(DemoAccounts accounts, DemoCourses courses) {
    UserResponse student1 = accounts.student(1);
    SubmissionResponse graded =
        submit(student1, courses.assignmentIds().get(0), "Решение первого задания.");
    submit(student1, courses.assignmentIds().get(2), "Решение третьего задания.");
    submit(
        accounts.student(2),
        courses.assignmentIds().get(1),
        "Решение второго задания, с опозданием.");
    security.runAs(
        accounts.teacher(),
        () ->
            submissionService.grade(
                graded.id(), new GradeRequest(90, "Хорошая работа, проверьте связи.")));
  }

  private SubmissionResponse submit(UserResponse student, Long assignmentId, String content) {
    return security.runAs(student, () -> submissionService.submit(assignmentId, content));
  }

  /** student1 отвечает верно, student2 выбирает только неверные варианты. */
  private void takeQuizzes(UserResponse student1, UserResponse student2, DemoCourses courses) {
    security.runAs(
        student1,
        () -> quizAttemptService.takeQuiz(courses.quizId(), answers(courses, option -> option)));
    security.runAs(
        student2,
        () -> quizAttemptService.takeQuiz(courses.quizId(), answers(courses, option -> !option)));
  }

  private Map<Long, Set<Long>> answers(DemoCourses courses, Predicate<Boolean> pickByCorrectFlag) {
    Map<Long, Set<Long>> answers = new HashMap<>();
    for (QuestionResponse question : courses.quizQuestions()) {
      answers.put(
          question.id(),
          Set.copyOf(
              question.options().stream()
                  .filter(option -> pickByCorrectFlag.test(option.correct()))
                  .map(option -> option.id())
                  .toList()));
    }
    return answers;
  }

  /** student1 проходит все уроки, преподаватель завершает курс и выдаёт сертификат. */
  private void finishCourse(
      DemoAccounts accounts, DemoCourses courses, EnrollmentResponse enrollment) {
    security.runAs(
        accounts.student(1),
        () ->
            courses
                .lessonIds()
                .forEach(lessonId -> progressService.completeLesson(enrollment.id(), lessonId)));
    security.runAs(accounts.teacher(), () -> progressService.issueCertificate(enrollment.id()));
  }

  private void review(UserResponse student, DemoCourses courses, ReviewRequest request) {
    security.runAs(student, () -> reviewService.create(courses.hibernateCourseId(), request));
  }
}
