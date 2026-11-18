package ru.mifi.learning.lazy;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import java.util.List;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.support.AbstractIntegrationTest;

/**
 * Число запросов при чтении преподавателя у списка курсов: репозиторий с графом против голого
 * {@code findAll()}.
 */
class NPlusOneIT extends AbstractIntegrationTest {

  private static final int COURSES = 5;

  @Autowired EntityManagerFactory entityManagerFactory;

  @BeforeEach
  void createCoursesWithDistinctTeachers() {
    for (int i = 0; i < COURSES; i++) {
      saveCourse(saveUser(Role.TEACHER));
    }
  }

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  @Test
  @DisplayName("список курсов с преподавателем читается одним запросом выборки и одним count")
  void courseList_usesSelectAndCountQueries() {
    // arrange
    statistics().clear();

    // act
    // размер страницы равен числу курсов: иначе Spring Data пропускает count как лишний
    Page<Course> page =
        courseRepository.findAll(Specification.unrestricted(), PageRequest.of(0, COURSES));
    List<String> emails = page.map(course -> course.getTeacher().getEmail()).getContent();
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(emails).hasSize(COURSES).doesNotContainNull();
    assertThat(queries).isEqualTo(2); // выборка курсов с категорией и преподавателем + count
  }

  @Test
  @DisplayName("так делать нельзя: findAll без графа даёт N+1 запросов за преподавателями")
  void naiveFindAll_causesNPlusOne() {
    // arrange
    statistics().clear();

    // act
    // Показательный антипример: teacher объявлен LAZY, поэтому каждый getTeacher().getEmail() идёт
    // в базу.
    List<String> emails =
        new TransactionTemplate(transactionManager)
            .execute(
                status ->
                    courseRepository.findAll().stream()
                        .map(course -> course.getTeacher().getEmail())
                        .toList());
    long queries = statistics().getPrepareStatementCount();

    // assert
    assertThat(emails).hasSize(COURSES).doesNotContainNull();
    assertThat(queries).isEqualTo(1 + COURSES); // 1 запрос курсов + по запросу на преподавателя
  }
}
