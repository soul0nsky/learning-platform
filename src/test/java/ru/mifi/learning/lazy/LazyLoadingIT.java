package ru.mifi.learning.lazy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import org.hibernate.Hibernate;
import org.hibernate.LazyInitializationException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.dto.CourseDetails;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.service.CourseService;
import ru.mifi.learning.support.AbstractIntegrationTest;
import ru.mifi.learning.support.TestData;

/**
 * Доказательства ленивой загрузки: сущность, прочитанная вне транзакции, не может догрузить
 * коллекцию, и четыре способа получить данные без исключения. Тесты не помечены
 * {@code @Transactional}: сессия закрывается сразу после вызова репозитория.
 */
class LazyLoadingIT extends AbstractIntegrationTest {

  private static final int MODULES = 2;
  private static final int LESSONS_PER_MODULE = 2;

  @Autowired EntityManagerFactory entityManagerFactory;
  @PersistenceContext EntityManager entityManager;
  @Autowired CourseService courseService;

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  private Course saveCourseWithStructure() {
    Category category = categoryRepository.save(TestData.category());
    return courseRepository.save(
        TestData.courseWithStructure(
            category, saveUser(Role.TEACHER), MODULES, LESSONS_PER_MODULE));
  }

  @Test
  @DisplayName("ленивая коллекция вне транзакции бросает LazyInitializationException")
  void lazyCollection_outsideTransaction_throwsLazyInitializationException() {
    // arrange
    Course saved = saveCourseWithStructure();
    statistics().clear();

    // act
    Course course = courseRepository.findById(saved.getId()).orElseThrow();
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(queries).isEqualTo(1); // только курс, модули не запрашивались
    assertThatThrownBy(() -> course.getModules().size())
        .isInstanceOf(LazyInitializationException.class);
  }

  @Test
  @DisplayName("EntityGraph грузит модули тем же запросом, исключения нет")
  void entityGraph_loadsModulesInOneQuery() {
    // arrange
    Course saved = saveCourseWithStructure();
    statistics().clear();

    // act
    Course course = courseRepository.findWithModulesById(saved.getId()).orElseThrow();
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(queries).isEqualTo(1);
    assertThat(course.getModules()).hasSize(MODULES);
  }

  @Test
  @DisplayName("join fetch в JPQL грузит модули тем же запросом, исключения нет")
  void joinFetch_loadsModulesInOneQuery() {
    // arrange
    Course saved = saveCourseWithStructure();
    statistics().clear();

    // act
    Course course =
        new TransactionTemplate(transactionManager)
            .execute(
                status ->
                    entityManager
                        .createQuery(
                            "select c from Course c left join fetch c.modules where c.id = :id",
                            Course.class)
                        .setParameter("id", saved.getId())
                        .getSingleResult());
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(queries).isEqualTo(1);
    assertThat(course.getModules()).hasSize(MODULES);
  }

  @Test
  @DisplayName("DTO, собранный сервисом внутри транзакции, содержит модули и уроки без исключения")
  void dtoInsideTransaction_noLazyException() {
    // arrange
    Course saved = saveCourseWithStructure();
    statistics().clear();

    // act
    CourseDetails details = courseService.getDetails(saved.getId());
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(queries).isEqualTo(3); // курс с модулями, теги, уроки
    assertThat(details.modules()).hasSize(MODULES);
    assertThat(details.modules())
        .allSatisfy(module -> assertThat(module.lessons()).hasSize(LESSONS_PER_MODULE));
  }

  @Test
  @DisplayName("Hibernate.initialize внутри транзакции делает коллекцию доступной снаружи")
  void hibernateInitialize_insideTransaction_thenAccessibleOutside() {
    // arrange
    Course saved = saveCourseWithStructure();
    statistics().clear();

    // act
    Course course =
        new TransactionTemplate(transactionManager)
            .execute(
                status -> {
                  Course loaded = courseRepository.findById(saved.getId()).orElseThrow();
                  Hibernate.initialize(loaded.getModules());
                  return loaded;
                });
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(queries).isEqualTo(2); // курс, затем модули отдельным запросом
    assertThat(Hibernate.isInitialized(course.getModules())).isTrue();
    assertThat(course.getModules()).hasSize(MODULES);
  }
}
