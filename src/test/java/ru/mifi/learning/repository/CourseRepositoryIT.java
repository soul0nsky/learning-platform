package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.hibernate.Hibernate;
import org.hibernate.LazyInitializationException;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.EntityFixtures;
import ru.mifi.learning.support.PostgresContainer;
import ru.mifi.learning.support.TestData;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class CourseRepositoryIT implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired EntityManagerFactory entityManagerFactory;
  @Autowired JdbcTemplate jdbc;
  @Autowired CourseRepository courseRepository;
  @Autowired LessonRepository lessonRepository;

  EntityFixtures fixtures;

  @BeforeEach
  void setUp() {
    fixtures = new EntityFixtures(entityManager);
  }

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  private long count(String table) {
    return jdbc.queryForObject("select count(*) from " + table, Long.class);
  }

  @Test
  @DisplayName("сохранение курса каскадом сохраняет модули, уроки и задания")
  void save_courseWithModulesAndLessons_cascadesPersist() {
    // arrange
    Category category = entityManager.persistAndFlush(TestData.category());
    User teacher = fixtures.teacher();
    Course course = TestData.courseWithStructure(category, teacher, 2, 2);

    // act
    courseRepository.saveAndFlush(course);

    // assert
    assertThat(count("modules")).isEqualTo(2);
    assertThat(count("lessons")).isEqualTo(4);
    assertThat(count("assignments")).isEqualTo(4);
  }

  @Test
  @DisplayName("создание, чтение, обновление и удаление курса")
  void crud_course_worksThroughRepository() {
    // arrange
    Course course =
        TestData.course(entityManager.persistAndFlush(TestData.category()), fixtures.teacher());
    course.setDurationWeeks(8);

    // act: create + read
    Long id = courseRepository.saveAndFlush(course).getId();
    entityManager.clear();
    Course found = courseRepository.findById(id).orElseThrow();

    // assert: create + read
    assertThat(found.getDurationWeeks()).isEqualTo(8);
    assertThat(found.getVersion()).isZero();

    // act: update
    found.setTitle("Новое название");
    courseRepository.saveAndFlush(found);

    entityManager.clear();
    Course updated = courseRepository.findById(id).orElseThrow();

    // assert: update перечитан из базы
    assertThat(updated.getTitle()).isEqualTo("Новое название");
    assertThat(updated.getVersion()).isEqualTo(1L);
    assertThat(updated.getUpdatedAt()).isNotNull();

    // act: delete
    courseRepository.deleteById(id);
    courseRepository.flush();

    // assert: delete
    assertThat(courseRepository.findById(id)).isEmpty();
  }

  @Test
  @DisplayName("удаление курса удаляет структуру каскадом и чистит course_tag, тег остаётся")
  void delete_courseWithStructureAndTag_cascadesAndKeepsTag() {
    // arrange
    CourseModule module = fixtures.moduleWithQuiz();
    Course course = module.getCourse();
    Tag tag = entityManager.persistAndFlush(TestData.tag());
    course.addTag(tag);
    entityManager.flush();
    assertThat(count("course_tag")).isEqualTo(1);

    // act
    courseRepository.delete(course);
    courseRepository.flush();

    // assert
    assertThat(count("modules")).isZero();
    assertThat(count("lessons")).isZero();
    assertThat(count("assignments")).isZero();
    assertThat(count("quizzes")).isZero();
    assertThat(count("questions")).isZero();
    assertThat(count("answer_options")).isZero();
    assertThat(count("course_tag")).isZero();
    assertThat(count("tags")).isEqualTo(1);
  }

  @Test
  @DisplayName("removeTag убирает строку course_tag, addTag добавляет")
  void addAndRemoveTag_updatesJoinTable() {
    // arrange
    Course course = fixtures.course(0, 0);
    Tag tag = entityManager.persistAndFlush(TestData.tag());

    // act
    course.addTag(tag);
    entityManager.flush();
    long afterAdd = count("course_tag");
    course.removeTag(tag);
    entityManager.flush();

    // assert
    assertThat(afterAdd).isEqualTo(1);
    assertThat(count("course_tag")).isZero();
  }

  @Test
  @DisplayName(
      "курс со структурой: модули с тестом и уроки читаются двумя запросами без MultipleBagFetchException")
  void findWithModulesById_thenLessonsByModuleIds_noMultipleBagFetchException() {
    // arrange
    CourseModule first = fixtures.moduleWithQuiz();
    Course saved = first.getCourse();
    CourseModule second = new CourseModule("Second", 1);
    saved.addModule(second);
    Lesson extra = new Lesson("Extra", 1);
    first.addLesson(extra);
    second.addLesson(new Lesson("S0", 0));
    second.addLesson(new Lesson("S1", 1));
    entityManager.flush();
    Long courseId = saved.getId();
    entityManager.clear();
    statistics().clear();

    // act
    Course course = courseRepository.findWithModulesById(courseId).orElseThrow();
    List<Long> moduleIds = course.getModules().stream().map(CourseModule::getId).toList();
    List<Lesson> lessons = lessonRepository.findByModuleIdInOrderByOrderIndexAscIdAsc(moduleIds);
    long statements = statistics().getPrepareStatementCount();
    entityManager.clear();

    // assert: вне сессии модули и тест доступны, порядок сохранён
    assertThat(statements).isEqualTo(2);
    assertThat(course.getModules())
        .extracting(CourseModule::getTitle)
        .containsExactly("Module 0", "Second");
    assertThat(course.getModules().get(0).getQuiz().getTitle()).startsWith("Quiz");
    assertThat(lessons).hasSize(4);
    assertThat(lessons).extracting(Lesson::getOrderIndex).containsExactly(0, 0, 1, 1);
  }

  @Test
  @DisplayName(
      "курс, загруженный без графа, вне сессии даёт LazyInitializationException на модулях")
  void findById_modulesOutsideSession_throwsLazyInitializationException() {
    // arrange
    Long courseId = fixtures.course(2, 1).getId();
    entityManager.clear();
    Course course = courseRepository.findById(courseId).orElseThrow();
    entityManager.clear();

    // act + assert
    assertThat(Hibernate.isInitialized(course.getModules())).isFalse();
    assertThatThrownBy(() -> course.getModules().size())
        .isInstanceOf(LazyInitializationException.class);
  }

  @Test
  @DisplayName("страница каталога по Specification грузит категорию и преподавателя без N+1")
  void findAll_specificationWithPage_loadsCategoryAndTeacherWithoutNPlusOne() {
    // arrange
    for (int i = 0; i < 3; i++) {
      fixtures.course(0, 0);
    }
    entityManager.clear();
    statistics().clear();

    // act
    Page<Course> page =
        courseRepository.findAll(
            (root, query, builder) -> builder.conjunction(), PageRequest.of(0, 2));
    for (Course course : page.getContent()) {
      assertThat(course.getCategory().getName()).isNotBlank();
      assertThat(course.getTeacher().getName()).isNotBlank();
    }
    long statements = statistics().getPrepareStatementCount();

    // assert: один запрос страницы и один счётчика, вместо 1 + 2 * N
    assertThat(page.getTotalElements()).isEqualTo(3);
    assertThat(page.getContent()).hasSize(2);
    assertThat(statements).isEqualTo(2);
  }

  @Test
  @DisplayName("exists-проверки для политики удаления отвечают по категории и преподавателю")
  void existsBy_categoryAndTeacher_reflectCourses() {
    // arrange
    Course course = fixtures.course(0, 0);

    // act + assert
    assertThat(courseRepository.existsByCategoryId(course.getCategory().getId())).isTrue();
    assertThat(courseRepository.existsByTeacherId(course.getTeacher().getId())).isTrue();
    assertThat(courseRepository.existsByTeacherId(-1L)).isFalse();
  }
}
