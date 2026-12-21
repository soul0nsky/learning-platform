package ru.mifi.learning.mapper;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import ru.mifi.learning.dto.CourseDetails;
import ru.mifi.learning.dto.CourseSummary;
import ru.mifi.learning.dto.LessonResponse;
import ru.mifi.learning.dto.LessonSummary;
import ru.mifi.learning.dto.ModuleDetails;
import ru.mifi.learning.dto.ModuleResponse;
import ru.mifi.learning.dto.QuizRef;
import ru.mifi.learning.dto.TagResponse;
import ru.mifi.learning.dto.UserRef;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseModule;
import ru.mifi.learning.entity.Lesson;
import ru.mifi.learning.entity.Quiz;
import ru.mifi.learning.entity.Tag;
import ru.mifi.learning.entity.User;

/**
 * Вызывать только внутри транзакции сервиса: маппер читает ленивые связи. Структуру курса он сам не
 * обходит: уроки приходят готовыми, отдельным запросом.
 */
@Mapper(
    componentModel = "spring",
    uses = {CategoryMapper.class, TagMapper.class})
public interface CourseMapper {

  CourseSummary toSummary(Course course);

  UserRef toUserRef(User user);

  QuizRef toQuizRef(Quiz quiz);

  LessonSummary toLessonSummary(Lesson lesson);

  @Mapping(target = "courseId", source = "course.id")
  ModuleResponse toModuleResponse(CourseModule module);

  @Mapping(target = "moduleId", source = "module.id")
  LessonResponse toLessonResponse(Lesson lesson);

  /** Теги в стабильном порядке: порядок элементов {@code Set} от запроса к запросу разный. */
  default List<TagResponse> toTagResponses(Set<Tag> tags) {
    return tags.stream()
        .sorted(Comparator.comparing(Tag::getName))
        .map(tag -> new TagResponse(tag.getId(), tag.getName()))
        .toList();
  }

  default CourseDetails toDetails(Course course, Map<Long, List<Lesson>> lessonsByModuleId) {
    CourseSummary summary = toSummary(course);
    List<ModuleDetails> modules =
        course.getModules().stream()
            .map(module -> toModuleDetails(module, lessonsByModuleId))
            .toList();
    return new CourseDetails(
        summary.id(),
        summary.title(),
        course.getDescription(),
        summary.category(),
        summary.teacher(),
        summary.durationWeeks(),
        summary.startDate(),
        summary.tags(),
        modules,
        course.getVersion());
  }

  private ModuleDetails toModuleDetails(
      CourseModule module, Map<Long, List<Lesson>> lessonsByModuleId) {
    List<LessonSummary> lessons =
        lessonsByModuleId.getOrDefault(module.getId(), List.of()).stream()
            .map(this::toLessonSummary)
            .toList();
    // У модуля без теста quiz равен null: колонка quiz_id пуста, и прокси не создаётся.
    QuizRef quiz = module.getQuiz() == null ? null : toQuizRef(module.getQuiz());
    return new ModuleDetails(
        module.getId(), module.getTitle(), module.getOrderIndex(), quiz, lessons);
  }
}
