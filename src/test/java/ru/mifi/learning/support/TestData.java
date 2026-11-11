package ru.mifi.learning.support;

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.Assignment;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.QuestionType;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Submission;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;

/** Фабрика несохранённых сущностей; уникальные поля (e-mail, имена) генерируются сами. */
public final class TestData {

  private static final AtomicInteger SEQUENCE = new AtomicInteger();

  private TestData() {}

  public static User user(Role role) {
    int n = SEQUENCE.incrementAndGet();
    return new User("User " + n, "user" + n + "@example.com", "{bcrypt}hash", role);
  }

  public static User user(String email) {
    return new User("User", email, "{bcrypt}hash", Role.STUDENT);
  }

  public static Category category() {
    return new Category("Category " + SEQUENCE.incrementAndGet());
  }

  public static Tag tag() {
    return new Tag("tag-" + SEQUENCE.incrementAndGet());
  }

  public static Course course(Category category, User teacher) {
    return new Course("Course " + SEQUENCE.incrementAndGet(), category, teacher);
  }

  /** Курс с модулями и уроками: {@code modules} модулей по {@code lessonsPerModule} уроков. */
  public static Course courseWithStructure(
      Category category, User teacher, int modules, int lessonsPerModule) {
    Course course = course(category, teacher);
    for (int m = 0; m < modules; m++) {
      CourseModule module = new CourseModule("Module " + m, m);
      course.addModule(module);
      for (int l = 0; l < lessonsPerModule; l++) {
        Lesson lesson = new Lesson("Lesson " + m + "." + l, l);
        module.addLesson(lesson);
        lesson.addAssignment(new Assignment("Assignment " + m + "." + l, 100));
      }
    }
    return course;
  }

  public static Enrollment enrollment(User student, Course course) {
    return new Enrollment(student, course, Instant.parse("2026-11-01T10:00:00Z"));
  }

  public static Submission submission(Assignment assignment, User student) {
    return new Submission(
        assignment, student, "solution", Instant.parse("2026-11-02T10:00:00Z"), false);
  }

  /** Тест с двумя вопросами; в каждом два варианта, первый верный. */
  public static Quiz quizWithQuestions() {
    Quiz quiz = new Quiz("Quiz " + SEQUENCE.incrementAndGet());
    for (int q = 0; q < 2; q++) {
      Question question = new Question("Question " + q, QuestionType.SINGLE_CHOICE, 1, q);
      question.addOption(new AnswerOption("right", true, 0));
      question.addOption(new AnswerOption("wrong", false, 1));
      quiz.addQuestion(question);
    }
    return quiz;
  }

  public static UUID certificateCode() {
    return UUID.randomUUID();
  }
}
