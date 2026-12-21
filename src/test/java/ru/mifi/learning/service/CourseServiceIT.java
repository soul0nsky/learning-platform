package ru.mifi.learning.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.dto.CourseDetails;
import ru.mifi.learning.dto.CourseSummary;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConflictException;
import ru.mifi.learning.repository.CourseReviewRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.repository.TagRepository;
import ru.mifi.learning.support.AbstractIntegrationTest;
import ru.mifi.learning.support.TestData;

class CourseServiceIT extends AbstractIntegrationTest {

  @Autowired CourseService courseService;
  @Autowired EntityManagerFactory entityManagerFactory;
  @Autowired TagRepository tagRepository;
  @Autowired EnrollmentRepository enrollmentRepository;
  @Autowired CourseReviewRepository reviewRepository;
  @Autowired SubmissionRepository submissionRepository;

  @AfterEach
  void clearSecurityContext() {
    SecurityContextHolder.clearContext();
  }

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  private long count(String table) {
    return jdbcTemplate.queryForObject("select count(*) from " + table, Long.class);
  }

  /** Сервис читает пользователя из контекста безопасности: подставляем токен вручную. */
  private void actAs(User user) {
    Jwt jwt =
        Jwt.withTokenValue("test")
            .header("alg", "none")
            .subject(String.valueOf(user.getId()))
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(60))
            .build();
    SecurityContextHolder.getContext()
        .setAuthentication(
            new JwtAuthenticationToken(
                jwt, List.of(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))));
  }

  /** Курс с двумя модулями по два урока, тестом в первом модуле и одним тегом. */
  private Course saveFullCourse(User teacher) {
    Category category = categoryRepository.save(TestData.category());
    Course course = TestData.courseWithStructure(category, teacher, 2, 2);
    course.getModules().get(0).setQuiz(TestData.quizWithQuestions());
    course.addTag(tagRepository.save(TestData.tag()));
    return courseRepository.save(course);
  }

  @Test
  @DisplayName("структура курса читается тремя запросами: курс с модулями и тестом, теги, уроки")
  void getDetails_loadsStructureInThreeQueries() {
    // arrange
    Course course = saveFullCourse(saveUser(Role.TEACHER));
    statistics().clear();

    // act
    CourseDetails details = courseService.getDetails(course.getId());
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(queries).isEqualTo(3); // курс+модули, теги, уроки
    assertThat(details.modules()).hasSize(2);
    assertThat(details.modules().get(0).lessons()).hasSize(2);
    assertThat(details.modules().get(1).lessons()).hasSize(2);
    assertThat(details.modules().get(0).quiz()).isNotNull();
    assertThat(details.modules().get(1).quiz()).isNull();
    assertThat(details.category().name()).isEqualTo(course.getCategory().getName());
    assertThat(details.tags()).hasSize(1);
  }

  @Test
  @DisplayName("модули не задваиваются, когда у курса несколько тегов (bag + set в одном графе)")
  void getDetails_courseWithTwoTags_modulesNotDuplicated() {
    // arrange
    Course course = saveFullCourse(saveUser(Role.TEACHER));
    Tag second = tagRepository.save(TestData.tag());
    jdbcTemplate.update(
        "insert into course_tag (course_id, tag_id) values (?, ?)", course.getId(), second.getId());

    // act
    CourseDetails details = courseService.getDetails(course.getId());

    // assert
    assertThat(details.tags()).hasSize(2);
    assertThat(details.modules()).hasSize(2);
  }

  @Test
  @DisplayName("курс без модулей читается без запроса уроков")
  void getDetails_courseWithoutModules_skipsLessonsQuery() {
    // arrange
    Course course = saveFullCourse(saveUser(Role.TEACHER));
    jdbcTemplate.execute("delete from answer_options");
    jdbcTemplate.execute("delete from questions");
    jdbcTemplate.execute("update modules set quiz_id = null");
    jdbcTemplate.execute("delete from quizzes");
    jdbcTemplate.execute("delete from assignments");
    jdbcTemplate.execute("delete from lessons");
    jdbcTemplate.execute("delete from modules");
    statistics().clear();

    // act
    CourseDetails details = courseService.getDetails(course.getId());

    // assert
    assertThat(details.modules()).isEmpty();
    assertThat(statistics().getPrepareStatementCount())
        .isEqualTo(2); // курс и теги; запроса уроков нет
  }

  @Test
  @DisplayName("страница каталога с категориями, преподавателями и тегами загружается без N+1")
  void list_pageOfCourses_loadsRelationsWithoutNPlusOne() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    for (int i = 0; i < 5; i++) {
      saveFullCourse(teacher);
    }
    statistics().clear();

    // act
    PageResponse<CourseSummary> page =
        courseService.list(null, null, null, null, PageRequest.of(0, 20));
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(page.content()).hasSize(5);
    assertThat(page.content()).allSatisfy(course -> assertThat(course.tags()).hasSize(1));
    assertThat(queries).isLessThanOrEqualTo(3);
  }

  @Test
  @DisplayName("удаление курса без данных студентов каскадом убирает всю структуру")
  void delete_courseWithoutLearningData_cascadesStructure() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    Course course = saveFullCourse(teacher);
    assertThat(count("modules")).isEqualTo(2);
    assertThat(count("course_tag")).isEqualTo(1);
    actAs(teacher);

    // act
    courseService.delete(course.getId());

    // assert
    assertThat(count("courses")).isZero();
    assertThat(count("modules")).isZero();
    assertThat(count("lessons")).isZero();
    assertThat(count("assignments")).isZero();
    assertThat(count("quizzes")).isZero();
    assertThat(count("questions")).isZero();
    assertThat(count("answer_options")).isZero();
    assertThat(count("course_tag")).isZero();
    assertThat(count("tags")).isEqualTo(1);
    assertThat(count("categories")).isEqualTo(1);
  }

  @Test
  @DisplayName("удаление курса с записью студента отклоняется, структура остаётся")
  void delete_courseWithEnrollments_returns409() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    Course course = saveFullCourse(teacher);
    enrollmentRepository.save(TestData.enrollment(saveUser(Role.STUDENT), course));
    actAs(teacher);

    // act + assert
    assertThatThrownBy(() -> courseService.delete(course.getId()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.getCode()).isEqualTo("COURSE_HAS_LEARNING_DATA"));
    assertThat(count("courses")).isEqualTo(1);
    assertThat(count("modules")).isEqualTo(2);
  }

  @Test
  @DisplayName("отзыв остаётся после отписки и тоже блокирует удаление курса")
  void delete_courseWithReviewOnly_returns409() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    Course course = saveFullCourse(teacher);
    reviewRepository.save(new CourseReview(course, saveUser(Role.STUDENT), 5, "ok"));
    actAs(teacher);

    // act + assert
    assertThatThrownBy(() -> courseService.delete(course.getId()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.getCode()).isEqualTo("COURSE_HAS_LEARNING_DATA"));
    assertThat(count("courses")).isEqualTo(1);
  }

  @Test
  @DisplayName("решение задания курса блокирует удаление курса")
  void delete_courseWithSubmission_returns409() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    Course course = saveFullCourse(teacher);
    User student = saveUser(Role.STUDENT);
    new TransactionTemplate(transactionManager)
        .executeWithoutResult(
            status -> {
              Course loaded = courseRepository.findById(course.getId()).orElseThrow();
              submissionRepository.save(
                  TestData.submission(
                      loaded.getModules().get(0).getLessons().get(0).getAssignments().get(0),
                      student));
            });
    actAs(teacher);

    // act + assert
    assertThatThrownBy(() -> courseService.delete(course.getId()))
        .isInstanceOfSatisfying(
            ConflictException.class,
            e -> assertThat(e.getCode()).isEqualTo("COURSE_HAS_LEARNING_DATA"));
    assertThat(count("submissions")).isEqualTo(1);
  }

  @Test
  @DisplayName("тег после удаления курса остаётся доступным")
  void delete_courseWithTag_keepsTag() {
    // arrange
    User teacher = saveUser(Role.TEACHER);
    Course course = saveFullCourse(teacher);
    actAs(teacher);

    // act
    courseService.delete(course.getId());

    // assert
    List<Tag> tags = tagRepository.findAll();
    assertThat(tags).hasSize(1);
  }
}
