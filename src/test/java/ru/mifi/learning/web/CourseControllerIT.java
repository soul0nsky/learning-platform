package ru.mifi.learning.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.support.TestData;

class CourseControllerIT extends CourseContentIntegrationTest {

  private String createBody(Long teacherId, Long... tagIds) {
    String tags = tagIds.length == 0 ? "" : ",\"tagIds\":" + java.util.Arrays.toString(tagIds);
    String teacherPart = teacherId == null ? "" : ",\"teacherId\":" + teacherId;
    return """
        {"title":"Java ORM","description":"Hibernate","categoryId":%d,
         "durationWeeks":6,"startDate":"2026-12-01"%s%s}"""
        .formatted(category.getId(), teacherPart, tags);
  }

  @Test
  @DisplayName("преподаватель создаёт курс себе: 201, Location, категория, преподаватель и теги")
  void create_byTeacher_returns201WithCategoryAndTeacher() throws Exception {
    // arrange
    Tag tag = tagRepository.save(TestData.tag());

    // act + assert
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(teacher), createBody(null, tag.getId())))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/api/courses/")))
        .andExpect(jsonPath("$.title").value("Java ORM"))
        .andExpect(jsonPath("$.category.id").value(category.getId()))
        .andExpect(jsonPath("$.category.name").value(category.getName()))
        .andExpect(jsonPath("$.teacher.id").value(teacher.getId()))
        .andExpect(jsonPath("$.teacher.name").value(teacher.getName()))
        .andExpect(jsonPath("$.tags[0].name").value(tag.getName()))
        .andExpect(jsonPath("$.durationWeeks").value(6))
        .andExpect(jsonPath("$.startDate").value("2026-12-01"))
        .andExpect(jsonPath("$.modules", empty()))
        .andExpect(jsonPath("$.version").value(0))
        .andExpect(jsonPath("$.teacher.email").doesNotExist());
  }

  @Test
  @DisplayName("администратор создаёт курс с teacherId преподавателя: 201")
  void create_byAdminWithTeacherId_returns201() throws Exception {
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(admin), createBody(teacher.getId())))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.teacher.id").value(teacher.getId()));
  }

  @Test
  @DisplayName("администратор без teacherId получает 400 TEACHER_ID_REQUIRED")
  void create_byAdminWithoutTeacherId_returns400() throws Exception {
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(admin), createBody(null)))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("TEACHER_ID_REQUIRED"));
  }

  @Test
  @DisplayName("teacherId студента: 422 NOT_A_TEACHER, несуществующего: 404 USER_NOT_FOUND")
  void create_teacherIdNotTeacher_returns422Or404() throws Exception {
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(admin), createBody(student.getId())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error").value("NOT_A_TEACHER"));
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(admin), createBody(9999L)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("USER_NOT_FOUND"));
  }

  @Test
  @DisplayName("преподаватель не создаёт курс на чужое имя: 403")
  void create_teacherIdOfAnotherTeacher_returns403() throws Exception {
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(teacher), createBody(otherTeacher.getId())))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("несуществующая категория или тег при создании: 404")
  void create_unknownCategoryOrTag_returns404() throws Exception {
    // arrange
    String unknownCategory = "{\"title\":\"X\",\"categoryId\":9999}";

    // act + assert
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(teacher), unknownCategory))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("CATEGORY_NOT_FOUND"));
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(teacher), createBody(null, 9999L)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("TAG_NOT_FOUND"));
  }

  @Test
  @DisplayName("пустое название, нет категории, срок > 52 недель: 400 с fieldErrors")
  void create_invalidBody_returns400WithFieldErrors() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/courses"), asUser(teacher), "{\"title\":\" \",\"durationWeeks\":99}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("title")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("categoryId")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("durationWeeks")));
  }

  @Test
  @DisplayName("студент не создаёт курс: 403; аноним: 401")
  void create_asStudentOrAnonymous_returns403And401() throws Exception {
    mockMvc
        .perform(withJson(post("/api/courses"), asUser(student), createBody(null)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("FORBIDDEN"));
    mockMvc
        .perform(
            post("/api/courses").contentType(MediaType.APPLICATION_JSON).content(createBody(null)))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("модули и уроки приходят в порядке orderIndex, без индекса встают в конец")
  void addModuleAndLessons_structureReturnedInOrder() throws Exception {
    // arrange
    long courseId =
        idOf(
            mockMvc
                .perform(withJson(post("/api/courses"), asUser(teacher), createBody(null)))
                .andReturn());
    long second =
        idOf(
            mockMvc
                .perform(
                    withJson(
                        post("/api/courses/{id}/modules", courseId),
                        asUser(teacher),
                        "{\"title\":\"Second\",\"orderIndex\":5}"))
                .andExpect(status().isCreated())
                .andReturn());
    long first =
        idOf(
            mockMvc
                .perform(
                    withJson(
                        post("/api/courses/{id}/modules", courseId),
                        asUser(teacher),
                        "{\"title\":\"First\",\"orderIndex\":0}"))
                .andReturn());
    String lessonBodyB = "{\"title\":\"Lesson B\",\"orderIndex\":2}";
    String lessonBodyA = "{\"title\":\"Lesson A\",\"orderIndex\":1}";
    String lessonLast = "{\"title\":\"Lesson Last\"}";

    // act
    for (String body : new String[] {lessonBodyB, lessonBodyA, lessonLast}) {
      mockMvc
          .perform(withJson(post("/api/modules/{id}/lessons", first), asUser(teacher), body))
          .andExpect(status().isCreated());
    }

    // assert
    mockMvc
        .perform(get("/api/courses/{id}", courseId))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modules[*].title").value(contains("First", "Second")))
        .andExpect(jsonPath("$.modules[0].id").value(first))
        .andExpect(jsonPath("$.modules[1].id").value(second))
        .andExpect(
            jsonPath("$.modules[0].lessons[*].title")
                .value(contains("Lesson A", "Lesson B", "Lesson Last")))
        .andExpect(jsonPath("$.modules[0].lessons[2].orderIndex").value(3))
        .andExpect(jsonPath("$.modules[1].lessons", empty()))
        .andExpect(jsonPath("$.modules[0].quiz").doesNotExist());
  }

  @Test
  @DisplayName("преподаватель курса меняет описание, администратор меняет преподавателя")
  void patch_changeTeacher_returns200() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);

    // act + assert: описание правит преподаватель курса
    mockMvc
        .perform(
            withJson(
                patch("/api/courses/{id}", course.getId()),
                asUser(teacher),
                "{\"description\":\"New text\",\"version\":0}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.description").value("New text"))
        .andExpect(jsonPath("$.title").value(course.getTitle()))
        .andExpect(jsonPath("$.version").value(1));

    // act + assert: преподавателя меняет администратор, версия растёт
    mockMvc
        .perform(
            withJson(
                patch("/api/courses/{id}", course.getId()),
                asUser(admin),
                "{\"teacherId\":%d,\"version\":1}".formatted(otherTeacher.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.teacher.id").value(otherTeacher.getId()))
        .andExpect(jsonPath("$.version").value(2));
  }

  @Test
  @DisplayName("смена преподавателя на студента: 422, категория не найдена: 404")
  void patch_invalidTeacherOrCategory_returns422And404() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);

    // act + assert
    mockMvc
        .perform(
            withJson(
                patch("/api/courses/{id}", course.getId()),
                asUser(teacher),
                "{\"teacherId\":%d,\"version\":0}".formatted(student.getId())))
        .andExpect(status().isUnprocessableEntity())
        .andExpect(jsonPath("$.error").value("NOT_A_TEACHER"));
    mockMvc
        .perform(
            withJson(
                patch("/api/courses/{id}", course.getId()),
                asUser(teacher),
                "{\"categoryId\":9999,\"version\":0}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("CATEGORY_NOT_FOUND"));
  }

  @Test
  @DisplayName("PATCH с устаревшей версией возвращает 409 STALE_VERSION")
  void patch_staleVersion_returns409() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);
    mockMvc
        .perform(
            withJson(
                patch("/api/courses/{id}", course.getId()),
                asUser(teacher),
                "{\"title\":\"First edit\",\"version\":0}"))
        .andExpect(status().isOk());

    // act + assert: второй клиент всё ещё держит версию 0
    mockMvc
        .perform(
            withJson(
                patch("/api/courses/{id}", course.getId()),
                asUser(teacher),
                "{\"title\":\"Second edit\",\"version\":0}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("STALE_VERSION"));
    mockMvc
        .perform(get("/api/courses/{id}", course.getId()))
        .andExpect(jsonPath("$.title").value("First edit"));
  }

  @Test
  @DisplayName("PATCH без version: 400; чужой преподаватель: 403; нет курса: 404; студент: 403")
  void patch_missingVersionForeignTeacherUnknownCourse_returnsErrors() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);
    String body = "{\"title\":\"Hacked\",\"version\":0}";

    // act + assert
    mockMvc
        .perform(withJson(patch("/api/courses/{id}", course.getId()), asUser(teacher), "{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("version")));
    mockMvc
        .perform(withJson(patch("/api/courses/{id}", course.getId()), asUser(otherTeacher), body))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(withJson(patch("/api/courses/{id}", 9999), asUser(admin), body))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"));
    mockMvc
        .perform(withJson(patch("/api/courses/{id}", course.getId()), asUser(student), body))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("фильтры по категории и тегу сужают каталог; пересечение даёт один курс")
  void list_filterByCategoryAndTag() throws Exception {
    // arrange
    Tag java = tagRepository.save(new Tag("java"));
    Tag sql = tagRepository.save(new Tag("sql"));
    Course inCategoryWithTag = emptyCourse(teacher);
    Course inCategoryNoTag = emptyCourse(teacher);
    Course otherCategory =
        courseRepository.save(
            TestData.course(categoryRepository.save(TestData.category()), teacher));
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", inCategoryWithTag.getId()),
                asUser(teacher),
                "{\"tagIds\":[%d,%d]}".formatted(java.getId(), sql.getId())))
        .andExpect(status().isOk());
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", otherCategory.getId()),
                asUser(teacher),
                "{\"tagIds\":[%d]}".formatted(java.getId())))
        .andExpect(status().isOk());

    // act + assert: только категория
    mockMvc
        .perform(get("/api/courses").param("categoryId", String.valueOf(category.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(
            jsonPath("$.content[*].id")
                .value(
                    contains(
                        inCategoryWithTag.getId().intValue(), inCategoryNoTag.getId().intValue())));

    // act + assert: категория + тег (без учёта регистра)
    mockMvc
        .perform(
            get("/api/courses")
                .param("categoryId", String.valueOf(category.getId()))
                .param("tag", "JAVA"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].id").value(inCategoryWithTag.getId()))
        .andExpect(jsonPath("$.content[0].category.name").value(category.getName()))
        .andExpect(jsonPath("$.content[0].teacher.id").value(teacher.getId()))
        .andExpect(jsonPath("$.content[0].tags[*].name").value(contains("java", "sql")));
  }

  @Test
  @DisplayName(
      "поиск q по названию (в т. ч. со спецсимволами), фильтр по преподавателю, сортировка")
  void list_searchTeacherAndSort_returnsExpectedPage() throws Exception {
    // arrange
    Course spring = courseRepository.save(TestData.course(category, teacher));
    spring.setTitle("Spring 100%_Boot");
    courseRepository.save(spring);
    Course hibernate = emptyCourse(otherTeacher);
    hibernate.setTitle("Hibernate");
    courseRepository.save(hibernate);

    // act + assert
    mockMvc
        .perform(get("/api/courses").param("q", "100%_b"))
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].title").value("Spring 100%_Boot"));
    mockMvc
        .perform(get("/api/courses").param("q", "%"))
        .andExpect(jsonPath("$.content", hasSize(1)));
    mockMvc
        .perform(get("/api/courses").param("teacherId", String.valueOf(otherTeacher.getId())))
        .andExpect(jsonPath("$.content[*].title").value(contains("Hibernate")));
    mockMvc
        .perform(get("/api/courses").param("sort", "title,desc").param("size", "1"))
        .andExpect(jsonPath("$.content[0].title").value("Spring 100%_Boot"))
        .andExpect(jsonPath("$.totalPages").value(2));
  }

  @Test
  @DisplayName("неверная сортировка, размер страницы и тип параметра: 400")
  void list_badParameters_returns400() throws Exception {
    mockMvc
        .perform(get("/api/courses").param("sort", "password,asc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_PARAMETER"));
    mockMvc
        .perform(get("/api/courses").param("sort", "title,sideways"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(get("/api/courses").param("size", "101"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"));
    mockMvc
        .perform(get("/api/courses").param("categoryId", "abc"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("BAD_PARAMETER"));
  }

  @Test
  @DisplayName("аноним читает каталог и курс: 200; несуществующий курс: 404")
  void get_anonymous_returns200And404() throws Exception {
    // arrange
    Course course = courseWithLesson(teacher);

    // act + assert
    mockMvc.perform(get("/api/courses")).andExpect(status().isOk());
    mockMvc
        .perform(get("/api/courses/{id}", course.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.modules", hasSize(1)))
        .andExpect(jsonPath("$.modules[0].lessons", hasSize(1)));
    mockMvc
        .perform(get("/api/courses/{id}", 9999))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"));
  }

  @Test
  @DisplayName("удаление курса без данных студентов: 204, затем 404")
  void delete_courseWithoutLearningData_returns204() throws Exception {
    // arrange
    Course course = courseWithLesson(teacher);

    // act + assert
    mockMvc
        .perform(delete("/api/courses/{id}", course.getId()).with(asUser(teacher)))
        .andExpect(status().isNoContent());
    mockMvc.perform(get("/api/courses/{id}", course.getId())).andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("удаление курса с записью студента: 409 COURSE_HAS_LEARNING_DATA")
  void delete_courseWithEnrollment_returns409() throws Exception {
    // arrange
    Course course = courseWithLesson(teacher);
    enroll(student, course);

    // act + assert
    mockMvc
        .perform(delete("/api/courses/{id}", course.getId()).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("COURSE_HAS_LEARNING_DATA"));
    mockMvc.perform(get("/api/courses/{id}", course.getId())).andExpect(status().isOk());
  }

  @Test
  @DisplayName("удаление курса: студент 403, чужой преподаватель 403, аноним 401, нет курса 404")
  void delete_forbiddenUnauthorizedOrUnknown_returnsErrors() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);

    // act + assert
    mockMvc
        .perform(delete("/api/courses/{id}", course.getId()).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/courses/{id}", course.getId()).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(delete("/api/courses/{id}", course.getId()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(delete("/api/courses/{id}", 9999).with(asUser(admin)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("PUT тегов заменяет набор; неизвестный тег 404; чужой преподаватель 403")
  void replaceTags_replacesSetAndValidates() throws Exception {
    // arrange
    Course course = emptyCourse(teacher);
    Tag a = tagRepository.save(TestData.tag());
    Tag b = tagRepository.save(TestData.tag());
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", course.getId()),
                asUser(teacher),
                "{\"tagIds\":[%d]}".formatted(a.getId())))
        .andExpect(status().isOk());

    // act + assert: набор заменяется целиком
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", course.getId()),
                asUser(teacher),
                "{\"tagIds\":[%d]}".formatted(b.getId())))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.tagIds").value(contains(b.getId().intValue())));
    mockMvc
        .perform(get("/api/courses/{id}", course.getId()))
        .andExpect(jsonPath("$.tags[*].id").value(contains(b.getId().intValue())));
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", course.getId()),
                asUser(teacher),
                "{\"tagIds\":[9999]}"))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            withJson(
                put("/api/courses/{id}/tags", course.getId()),
                asUser(otherTeacher),
                "{\"tagIds\":[]}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(withJson(put("/api/courses/{id}/tags", course.getId()), asUser(teacher), "{}"))
        .andExpect(status().isBadRequest());
  }
}
