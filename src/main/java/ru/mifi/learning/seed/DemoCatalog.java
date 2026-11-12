package ru.mifi.learning.seed;

import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.dto.AssignmentRequest;
import ru.mifi.learning.dto.CategoryRequest;
import ru.mifi.learning.dto.CourseCreateRequest;
import ru.mifi.learning.dto.LessonRequest;
import ru.mifi.learning.dto.ModuleRequest;
import ru.mifi.learning.dto.TagRequest;
import ru.mifi.learning.dto.UserResponse;
import ru.mifi.learning.service.AssignmentService;
import ru.mifi.learning.service.CategoryService;
import ru.mifi.learning.service.CourseContentService;
import ru.mifi.learning.service.CourseService;
import ru.mifi.learning.service.TagService;

/** Шаг 2: категории, теги, курс со структурой и два курса без структуры для фильтров. */
@Component
@RequiredArgsConstructor
class DemoCatalog {

  private static final List<String> LESSON_TITLES =
      List.of(
          "Что такое ORM",
          "Сущности и аннотации",
          "Связи между сущностями",
          "Запросы и JOIN FETCH");

  private final CategoryService categoryService;
  private final TagService tagService;
  private final CourseService courseService;
  private final CourseContentService contentService;
  private final AssignmentService assignmentService;
  private final DemoQuizzes quizzes;
  private final SeedSecurity security;

  DemoCourses create(DemoAccounts accounts) {
    List<Long> categories = createCategories(accounts.admin());
    List<Long> tags = createTags(accounts.admin());
    return security.runAs(accounts.teacher(), () -> createCourses(accounts, categories, tags));
  }

  private List<Long> createCategories(UserResponse admin) {
    return security.runAs(
        admin,
        () ->
            List.of("Программирование", "Базы данных", "Инструменты").stream()
                .map(name -> categoryService.create(new CategoryRequest(name)).id())
                .toList());
  }

  private List<Long> createTags(UserResponse admin) {
    return security.runAs(
        admin,
        () ->
            List.of("java", "hibernate", "sql", "spring", "postgresql").stream()
                .map(name -> tagService.create(new TagRequest(name)).id())
                .toList());
  }

  private DemoCourses createCourses(DemoAccounts accounts, List<Long> categories, List<Long> tags) {
    Long courseId =
        courseService
            .create(
                new CourseCreateRequest(
                    "Основы Hibernate",
                    "Сущности, связи, ленивая загрузка и запросы на Hibernate 6.",
                    categories.get(0),
                    null,
                    6,
                    LocalDate.now(),
                    Set.of(tags.get(0), tags.get(1))))
            .id();
    Long secondCourseId =
        createPlainCourse(
            "SQL для разработчиков", categories.get(1), Set.of(tags.get(2), tags.get(4)));
    createPlainCourse("Spring Boot с нуля", categories.get(2), Set.of(tags.get(0), tags.get(3)));
    return buildStructure(courseId, secondCourseId);
  }

  private Long createPlainCourse(String title, Long categoryId, Set<Long> tagIds) {
    return courseService
        .create(
            new CourseCreateRequest(
                title,
                "Курс без модулей: нужен для фильтров каталога.",
                categoryId,
                null,
                4,
                null,
                tagIds))
        .id();
  }

  /** Два модуля по два урока, задание в каждом уроке, тест в каждом модуле. */
  private DemoCourses buildStructure(Long courseId, Long secondCourseId) {
    List<Long> lessonIds = new ArrayList<>();
    List<Long> assignmentIds = new ArrayList<>();
    DemoQuizzes.DemoQuiz firstQuiz = null;
    for (int m = 0; m < 2; m++) {
      Long moduleId =
          contentService
              .addModule(
                  courseId,
                  new ModuleRequest("Модуль " + (m + 1), "Часть " + (m + 1) + " курса", null))
              .id();
      for (int l = 0; l < 2; l++) {
        int number = m * 2 + l;
        Long lessonId = addLesson(moduleId, number);
        lessonIds.add(lessonId);
        assignmentIds.add(addAssignment(lessonId, number));
      }
      DemoQuizzes.DemoQuiz quiz =
          m == 0 ? quizzes.addEntitiesQuiz(moduleId) : quizzes.addRelationsQuiz(moduleId);
      if (m == 0) {
        firstQuiz = quiz;
      }
    }
    return new DemoCourses(
        courseId, secondCourseId, lessonIds, assignmentIds, firstQuiz.id(), firstQuiz.questions());
  }

  private Long addLesson(Long moduleId, int number) {
    String title = LESSON_TITLES.get(number);
    return contentService
        .addLesson(
            moduleId, new LessonRequest(title, "Конспект урока «" + title + "».", null, null))
        .id();
  }

  /** Задание второго урока просрочено: решение по нему получит признак «поздно». */
  private Long addAssignment(Long lessonId, int number) {
    Instant due =
        number == 1
            ? Instant.now().minus(3, ChronoUnit.DAYS)
            : Instant.now().plus(30, ChronoUnit.DAYS);
    return assignmentService
        .create(
            lessonId,
            new AssignmentRequest(
                "Задание " + (number + 1), "Выполните практическое задание.", due, 100))
        .id();
  }
}
