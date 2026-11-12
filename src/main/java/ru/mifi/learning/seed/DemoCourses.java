package ru.mifi.learning.seed;

import java.util.List;
import ru.mifi.learning.dto.QuestionResponse;

/** Что создал каталог и что нужно шагу обучения: идентификаторы курсов, уроков, заданий и теста. */
record DemoCourses(
    Long hibernateCourseId,
    Long secondCourseId,
    List<Long> lessonIds,
    List<Long> assignmentIds,
    Long quizId,
    List<QuestionResponse> quizQuestions) {}
