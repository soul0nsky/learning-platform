package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.AbstractEnrollmentIT;

class ProgressControllerIT extends AbstractEnrollmentIT {

  private static final String COMPLETION = "/api/enrollments/{id}/lessons/{lessonId}/completion";
  private static final String UUID_PATTERN =
      "[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

  User admin;
  User teacher;
  User student;
  Course course;
  List<Lesson> lessons;
  Enrollment enrollment;

  @BeforeEach
  void setUp() {
    admin = saveUser(Role.ADMIN);
    teacher = saveUser(Role.TEACHER);
    student = saveUser(Role.STUDENT);
    course = saveCourse(teacher, 1, 2);
    lessons = lessonsOf(course);
    enrollment = enroll(student, course);
  }

  @Test
  @DisplayName(
      "урок отмечается пройденным, повторный PUT идемпотентен: 200 и одна строка прогресса")
  void completion_twice_isIdempotent() throws Exception {
    // act + assert: первый вызов
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), lessons.get(0).getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.enrollmentId").value(enrollment.getId()))
        .andExpect(jsonPath("$.completedLessons").value(1))
        .andExpect(jsonPath("$.totalLessons").value(2))
        .andExpect(jsonPath("$.percent").value(50));

    // act + assert: повтор
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), lessons.get(0).getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.completedLessons").value(1))
        .andExpect(jsonPath("$.percent").value(50));
    assertThat(progressRepository.countByEnrollmentId(enrollment.getId())).isEqualTo(1);
  }

  @Test
  @DisplayName("чужая запись - 403 NOT_ENROLLED, преподаватель - 403, без токена - 401")
  void completion_foreignOrWrongRole_returns403And401() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), lessons.get(0).getId()).with(asUser(other)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), lessons.get(0).getId()).with(asUser(teacher)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), lessons.get(0).getId()))
        .andExpect(status().isUnauthorized());
    assertThat(progressRepository.count()).isZero();
  }

  @Test
  @DisplayName("урок другого курса - 400, несуществующие запись или урок - 404")
  void completion_wrongLessonOrUnknownIds_returns400And404() throws Exception {
    // arrange
    Course foreign = saveCourse(teacher, 1, 1);
    Lesson foreignLesson = lessonsOf(foreign).get(0);

    // act + assert
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), foreignLesson.getId()).with(asUser(student)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("LESSON_NOT_IN_COURSE"));
    mockMvc
        .perform(put(COMPLETION, enrollment.getId(), 9999).with(asUser(student)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("LESSON_NOT_FOUND"));
    mockMvc
        .perform(put(COMPLETION, 9999, lessons.get(0).getId()).with(asUser(student)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("ENROLLMENT_NOT_FOUND"));
    assertThat(progressRepository.count()).isZero();
  }

  @Test
  @DisplayName("сертификат без всех пройденных уроков - 409 COURSE_NOT_FINISHED")
  void certificate_notFinished_returns409() throws Exception {
    // arrange
    complete(enrollment, lessons.get(0));

    // act + assert
    mockMvc
        .perform(
            post("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(teacher)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FINISHED"));
    assertThat(certificateRepository.count()).isZero();
    assertThat(enrollmentRepository.findById(enrollment.getId()).orElseThrow().getStatus())
        .isEqualTo(EnrollmentStatus.ACTIVE);
  }

  @Test
  @DisplayName("все уроки пройдены: 201, UUID-код, запись COMPLETED; повтор - 409, отписка - 409")
  void certificate_finished_returns201_thenConflicts() throws Exception {
    // arrange
    lessons.forEach(lesson -> complete(enrollment, lesson));

    // act + assert: выдача
    mockMvc
        .perform(
            post("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(teacher)))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(teacher)))
        .andDo(locationOpens(asUser(student)))
        .andExpect(jsonPath("$.code").value(matchesPattern(UUID_PATTERN)))
        .andExpect(jsonPath("$.finalScorePercent").value(100))
        .andExpect(jsonPath("$.courseId").value(course.getId()))
        .andExpect(jsonPath("$.studentId").value(student.getId()))
        .andExpect(jsonPath("$.issuedAt").exists());
    Enrollment completed = enrollmentRepository.findById(enrollment.getId()).orElseThrow();
    assertThat(completed.getStatus()).isEqualTo(EnrollmentStatus.COMPLETED);
    assertThat(completed.getCompletedAt()).isNotNull();

    // act + assert: повторная выдача и отписка
    mockMvc
        .perform(post("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_COMPLETED"));
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(student)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ENROLLMENT_COMPLETED"));
    assertThat(certificateRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("сертификат: студент и чужой преподаватель - 403, нет записи - 404")
  void certificate_forbiddenAndNotFound() throws Exception {
    // arrange
    User foreignTeacher = saveUser(Role.TEACHER);
    lessons.forEach(lesson -> complete(enrollment, lesson));

    // act + assert
    mockMvc
        .perform(
            post("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/enrollments/{id}/certificate", enrollment.getId())
                .with(asUser(foreignTeacher)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(post("/api/enrollments/{id}/certificate", 9999).with(asUser(teacher)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("ENROLLMENT_NOT_FOUND"));
    assertThat(certificateRepository.count()).isZero();
  }

  @Test
  @DisplayName("студент видит свои сертификаты, чужие - 403, администратор видит любые")
  void certificates_ofStudent_ownOrAdmin() throws Exception {
    // arrange
    lessons.forEach(lesson -> complete(enrollment, lesson));
    mockMvc
        .perform(
            post("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(teacher)))
        .andExpect(status().isCreated());
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(get("/api/users/{id}/certificates", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)))
        .andExpect(jsonPath("$[0].courseId").value(course.getId()))
        .andExpect(jsonPath("$[0].studentId").value(student.getId()))
        .andExpect(jsonPath("$[0].code").value(matchesPattern(UUID_PATTERN)));
    mockMvc
        .perform(get("/api/users/{id}/certificates", student.getId()).with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(1)));
    mockMvc
        .perform(get("/api/users/{id}/certificates", other.getId()).with(asUser(other)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$", hasSize(0)));
    mockMvc
        .perform(get("/api/users/{id}/certificates", student.getId()).with(asUser(other)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/users/{id}/certificates", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName(
      "GET сертификата: чужой студент 403, записи без сертификата и несуществующей записи 404")
  void getCertificate_forbiddenAndNotFound() throws Exception {
    mockMvc
        .perform(
            get("/api/enrollments/{id}/certificate", enrollment.getId())
                .with(asUser(saveUser(Role.STUDENT))))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/enrollments/{id}/certificate", enrollment.getId()).with(asUser(student)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/enrollments/{id}/certificate", 999_999).with(asUser(admin)))
        .andExpect(status().isNotFound());
  }
}
