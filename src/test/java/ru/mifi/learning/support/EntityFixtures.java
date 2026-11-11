package ru.mifi.learning.support;

import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;

/** Сохраняет в базу типовые наборы сущностей для тестов репозиториев. */
public final class EntityFixtures {

  private final TestEntityManager entityManager;

  public EntityFixtures(TestEntityManager entityManager) {
    this.entityManager = entityManager;
  }

  public User student() {
    return entityManager.persistAndFlush(TestData.user(Role.STUDENT));
  }

  public User teacher() {
    return entityManager.persistAndFlush(TestData.user(Role.TEACHER));
  }

  /** Курс с модулями и уроками (в каждом уроке одно задание), сохранённый каскадом. */
  public Course course(int modules, int lessonsPerModule) {
    Category category = entityManager.persistAndFlush(TestData.category());
    Course course = TestData.courseWithStructure(category, teacher(), modules, lessonsPerModule);
    return entityManager.persistAndFlush(course);
  }

  /** Курс с одним модулем, у которого есть тест с двумя вопросами по два варианта. */
  public CourseModule moduleWithQuiz() {
    Course course = course(1, 1);
    CourseModule module = course.getModules().get(0);
    module.setQuiz(TestData.quizWithQuestions());
    entityManager.flush();
    return module;
  }
}
