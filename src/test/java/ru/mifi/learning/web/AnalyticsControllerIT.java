package ru.mifi.learning.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.AbstractIntegrationTest;

class AnalyticsControllerIT extends AbstractIntegrationTest {

  private static final String COURSE_STATS = "/api/analytics/courses/{id}";
  private static final String TOP_STUDENTS = "/api/analytics/courses/{id}/top-students";
  private static final String STUDENT = "/api/analytics/students/{id}";

  User admin;
  User teacher;
  User student;
  Course course;

  @BeforeEach
  void setUp() {
    admin = saveUser(Role.ADMIN);
    teacher = saveUser(Role.TEACHER);
    student = saveUser(Role.STUDENT);
    course = saveCourse(teacher);
  }

  @Test
  @DisplayName("статистика курса: преподаватель курса получает 200 и все поля")
  void courseStats_teacher_returns200() throws Exception {
    mockMvc
        .perform(get(COURSE_STATS, course.getId()).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enrolled").value(0))
        .andExpect(jsonPath("$.completed").value(0))
        .andExpect(jsonPath("$.avgRating").doesNotExist())
        .andExpect(jsonPath("$.submissionsPending").value(0))
        .andExpect(jsonPath("$.submissionsGraded").value(0));
  }

  @Test
  @DisplayName("статистика курса: администратору доступна, без токена - 401, студенту - 403")
  void courseStats_adminStudentAnonymous_returns200And403And401() throws Exception {
    mockMvc
        .perform(get(COURSE_STATS, course.getId()).with(asUser(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get(COURSE_STATS, course.getId()).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get(COURSE_STATS, course.getId())).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("статистика курса: чужой преподаватель - 403 NOT_COURSE_TEACHER")
  void courseStats_otherTeacher_returns403() throws Exception {
    // arrange
    User other = saveUser(Role.TEACHER);

    // act + assert
    mockMvc
        .perform(get(COURSE_STATS, course.getId()).with(asUser(other)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
  }

  @Test
  @DisplayName("статистика курса: нет курса - 404 COURSE_NOT_FOUND")
  void courseStats_notFound_returns404() throws Exception {
    mockMvc
        .perform(get(COURSE_STATS, 999_999).with(asUser(teacher)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"));
  }

  @Test
  @DisplayName("рейтинг: по умолчанию 200 и пустой список")
  void topStudents_default_returns200() throws Exception {
    mockMvc
        .perform(get(TOP_STUDENTS, course.getId()).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)));
  }

  @Test
  @DisplayName("рейтинг: limit вне диапазона 1..50 - 400")
  void topStudents_limitOutOfRange_returns400() throws Exception {
    mockMvc
        .perform(get(TOP_STUDENTS, course.getId()).param("limit", "0").with(asUser(teacher)))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get(TOP_STUDENTS, course.getId()).param("limit", "51").with(asUser(teacher)))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("успеваемость: студент смотрит себя - 200")
  void studentPerformance_self_returns200() throws Exception {
    mockMvc
        .perform(get(STUDENT, student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.studentId").value(student.getId()))
        .andExpect(jsonPath("$.courses", hasSize(0)));
  }

  @Test
  @DisplayName(
      "успеваемость: чужого студента смотреть нельзя - 403, администратор может, несуществующий - 404")
  void studentPerformance_foreign_returns403() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(get(STUDENT, student.getId()).with(asUser(other)))
        .andExpect(status().isForbidden());
    mockMvc.perform(get(STUDENT, student.getId()).with(asUser(admin))).andExpect(status().isOk());
    mockMvc
        .perform(get(STUDENT, 999_999).with(asUser(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
  }
}
