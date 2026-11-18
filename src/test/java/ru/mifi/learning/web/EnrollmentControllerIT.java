package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.AbstractEnrollmentIT;

class EnrollmentControllerIT extends AbstractEnrollmentIT {

  User admin;
  User teacher;
  User student;
  Course course;

  @BeforeEach
  void setUp() {
    admin = saveUser(Role.ADMIN);
    teacher = saveUser(Role.TEACHER);
    student = saveUser(Role.STUDENT);
    course = saveCourse(teacher, 1, 2);
  }

  @Test
  @DisplayName("студент записывает себя на курс: 201, Location и тело записи")
  void enroll_student_returns201() throws Exception {
    // act + assert
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(student)))
        .andExpect(
            header()
                .string(
                    "Location",
                    containsString(
                        "/api/courses/" + course.getId() + "/enrollments/" + student.getId())))
        .andExpect(jsonPath("$.courseId").value(course.getId()))
        .andExpect(jsonPath("$.studentId").value(student.getId()))
        .andExpect(jsonPath("$.status").value("ACTIVE"))
        .andExpect(jsonPath("$.enrolledAt").exists())
        .andExpect(jsonPath("$.completedAt").doesNotExist());
    assertThat(enrollmentRepository.existsByStudentIdAndCourseId(student.getId(), course.getId()))
        .isTrue();
  }

  @Test
  @DisplayName("администратор записывает указанного студента")
  void enroll_adminWithStudentId_returns201() throws Exception {
    // act + assert
    mockMvc
        .perform(
            post("/api/courses/{id}/enrollments", course.getId())
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentId\":" + student.getId() + "}"))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.studentId").value(student.getId()));
  }

  @Test
  @DisplayName("администратор без studentId получает 400 STUDENT_ID_REQUIRED")
  void enroll_adminWithoutStudentId_returns400() throws Exception {
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(admin)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("STUDENT_ID_REQUIRED"));
  }

  @Test
  @DisplayName("повторная запись возвращает 409 ALREADY_ENROLLED")
  void enroll_twice_returns409AlreadyEnrolled() throws Exception {
    // arrange
    enroll(student, course);

    // act + assert
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_ENROLLED"))
        .andExpect(jsonPath("$.status").value(409));
    assertThat(enrollmentRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("преподаватель не может записаться на курс: 422 NOT_A_STUDENT")
  void enroll_teacherAsStudent_returns422NotAStudent() throws Exception {
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(teacher)))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error").value("NOT_A_STUDENT"));
    assertThat(enrollmentRepository.count()).isZero();
  }

  @Test
  @DisplayName("администратор не может записать преподавателя: 422 NOT_A_STUDENT")
  void enroll_adminWithTeacherId_returns422() throws Exception {
    mockMvc
        .perform(
            post("/api/courses/{id}/enrollments", course.getId())
                .with(asUser(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentId\":" + teacher.getId() + "}"))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error").value("NOT_A_STUDENT"));
  }

  @Test
  @DisplayName("студент не записывает другого студента: 403")
  void enroll_otherStudentId_returns403() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(
            post("/api/courses/{id}/enrollments", course.getId())
                .with(asUser(student))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"studentId\":" + other.getId() + "}"))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("запись без токена - 401, на несуществующий курс - 404")
  void enroll_noTokenOrUnknownCourse_returns401And404() throws Exception {
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", 9999).with(asUser(student)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"));
  }

  @Test
  @DisplayName("отписка удаляет запись и прогресс по урокам: 204")
  void unenroll_returns204_andProgressRemoved() throws Exception {
    // arrange
    Enrollment enrollment = enrollAndComplete(student, course, lessonsOf(course));
    assertThat(progressRepository.countByEnrollmentId(enrollment.getId())).isEqualTo(2);

    // act
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(student)))
        .andExpect(status().isNoContent());

    // assert
    assertThat(enrollmentRepository.count()).isZero();
    assertThat(progressRepository.count()).isZero();
  }

  @Test
  @DisplayName("преподаватель курса и администратор отписывают студента")
  void unenroll_byTeacherAndAdmin_returns204() throws Exception {
    // arrange
    User second = saveUser(Role.STUDENT);
    enroll(student, course);
    enroll(second, course);

    // act + assert
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(teacher)))
        .andExpect(status().isNoContent());
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), second.getId())
                .with(asUser(admin)))
        .andExpect(status().isNoContent());
    assertThat(enrollmentRepository.count()).isZero();
  }

  @Test
  @DisplayName("чужой студент и чужой преподаватель не отписывают: 403")
  void unenroll_foreignStudentOrTeacher_returns403() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);
    User foreignTeacher = saveUser(Role.TEACHER);
    enroll(student, course);

    // act + assert
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(other)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(foreignTeacher)))
        .andExpect(status().isForbidden());
    assertThat(enrollmentRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("отписка без записи - 404 ENROLLMENT_NOT_FOUND, завершённая запись - 409")
  void unenroll_missingOrCompleted_returns404And409() throws Exception {
    // act + assert: записи нет
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(student)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("ENROLLMENT_NOT_FOUND"));

    // arrange: запись завершена
    Enrollment enrollment = enroll(student, course);
    enrollment.complete(Instant.now());
    enrollmentRepository.save(enrollment);

    // act + assert
    mockMvc
        .perform(
            delete("/api/courses/{id}/enrollments/{studentId}", course.getId(), student.getId())
                .with(asUser(student)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ENROLLMENT_COMPLETED"));
  }

  @Test
  @DisplayName("преподаватель курса получает страницу студентов с прогрессом")
  void students_ofCourse_returnsPage() throws Exception {
    // arrange
    User second = saveUser(Role.STUDENT);
    User third = saveUser(Role.STUDENT);
    var lessons = lessonsOf(course);
    enrollAndComplete(student, course, lessons);
    enrollAndComplete(second, course, lessons.subList(0, 1));
    enroll(third, course);

    // act + assert
    mockMvc
        .perform(
            get("/api/courses/{id}/students", course.getId())
                .param("size", "2")
                .with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(jsonPath("$.totalElements").value(3))
        .andExpect(jsonPath("$.totalPages").value(2))
        .andExpect(
            jsonPath(
                "$.content[*].studentId",
                contains(student.getId().intValue(), second.getId().intValue())))
        .andExpect(jsonPath("$.content[*].progressPercent", contains(100, 50)))
        .andExpect(jsonPath("$.content[0].name").value(student.getName()))
        .andExpect(jsonPath("$.content[0].email").value(student.getEmail()))
        .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
        .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
    mockMvc
        .perform(
            get("/api/courses/{id}/students", course.getId())
                .param("page", "1")
                .param("size", "2")
                .with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].progressPercent").value(0));
  }

  @Test
  @DisplayName(
      "список студентов: чужой преподаватель и студент - 403, нет курса - 404, без токена - 401")
  void students_forbiddenNotFoundUnauthorized() throws Exception {
    // arrange
    User foreignTeacher = saveUser(Role.TEACHER);

    // act + assert
    mockMvc
        .perform(get("/api/courses/{id}/students", course.getId()).with(asUser(foreignTeacher)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(get("/api/courses/{id}/students", course.getId()).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/courses/{id}/students", 9999).with(asUser(teacher)))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(get("/api/courses/{id}/students", course.getId()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            get("/api/courses/{id}/students", course.getId())
                .param("size", "0")
                .with(asUser(teacher)))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("студент видит свои курсы с процентом прогресса")
  void courses_ofStudent_returnsPageWithProgress() throws Exception {
    // arrange
    Course second = saveCourse(teacher, 1, 4);
    enrollAndComplete(student, course, lessonsOf(course).subList(0, 1));
    enrollAndComplete(student, second, lessonsOf(second).subList(0, 3));

    // act + assert
    mockMvc
        .perform(get("/api/users/{id}/courses", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(
            jsonPath(
                "$.content[*].courseId",
                containsInAnyOrder(course.getId().intValue(), second.getId().intValue())))
        .andExpect(
            jsonPath(
                "$.content[?(@.courseId == " + course.getId() + ")].progressPercent", contains(50)))
        .andExpect(
            jsonPath(
                "$.content[?(@.courseId == " + second.getId() + ")].progressPercent", contains(75)))
        .andExpect(jsonPath("$.content[0].title").exists())
        .andExpect(jsonPath("$.content[0].status").value("ACTIVE"))
        .andExpect(jsonPath("$.content[0].enrolledAt").exists());
  }

  @Test
  @DisplayName("фильтр status отбирает завершённые записи")
  void courses_ofStudentWithStatus_filtersEnrollments() throws Exception {
    // arrange
    Course second = saveCourse(teacher, 1, 1);
    enroll(student, course);
    Enrollment done = enroll(student, second);
    done.complete(Instant.now());
    enrollmentRepository.save(done);

    // act + assert
    mockMvc
        .perform(
            get("/api/users/{id}/courses", student.getId())
                .param("status", "COMPLETED")
                .with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].courseId").value(second.getId()))
        .andExpect(jsonPath("$.content[0].status").value("COMPLETED"));
    mockMvc
        .perform(
            get("/api/users/{id}/courses", student.getId())
                .param("status", "BROKEN")
                .with(asUser(student)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_PARAMETER"));
  }

  @Test
  @DisplayName("курсы студента: чужой - 403, нет пользователя - 404, без токена - 401")
  void courses_ofStudent_forbiddenNotFoundUnauthorized() throws Exception {
    // arrange
    User other = saveUser(Role.STUDENT);

    // act + assert
    mockMvc
        .perform(get("/api/users/{id}/courses", student.getId()).with(asUser(other)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/users/{id}/courses", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
    mockMvc
        .perform(get("/api/users/{id}/courses", student.getId()))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("GET записи: сам студент и преподаватель курса 200, другой студент 403")
  void getEnrollment_ownerOrTeacherOnly() throws Exception {
    mockMvc
        .perform(post("/api/courses/{id}/enrollments", course.getId()).with(asUser(student)))
        .andExpect(status().isCreated());
    String path = "/api/courses/" + course.getId() + "/enrollments/" + student.getId();
    mockMvc.perform(get(path).with(asUser(teacher))).andExpect(status().isOk());
    mockMvc
        .perform(get(path).with(asUser(saveUser(Role.STUDENT))))
        .andExpect(status().isForbidden());
  }
}
