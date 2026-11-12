package ru.mifi.learning.service.impl;

import static ru.mifi.learning.service.impl.EntityFinder.findOrThrow;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.mifi.learning.dto.CoursePerformance;
import ru.mifi.learning.dto.CourseQuizBest;
import ru.mifi.learning.dto.CourseStats;
import ru.mifi.learning.dto.StudentAssignmentAverage;
import ru.mifi.learning.dto.StudentPerformance;
import ru.mifi.learning.dto.StudentQuizBest;
import ru.mifi.learning.dto.TopStudent;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.exception.NotFoundException;
import ru.mifi.learning.repository.AnalyticsQueries;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.UserRepository;
import ru.mifi.learning.security.AccessPolicy;
import ru.mifi.learning.service.AnalyticsService;

@Service
@RequiredArgsConstructor
public class AnalyticsServiceImpl implements AnalyticsService {

  private final AnalyticsQueries queries;
  private final CourseRepository courseRepository;
  private final UserRepository userRepository;
  private final AccessPolicy accessPolicy;

  @Override
  @Transactional(readOnly = true)
  public CourseStats courseStats(Long courseId) {
    requireTeacherOfCourse(courseId);
    CourseStats stats = queries.courseStats(courseId);
    return new CourseStats(
        stats.enrolled(),
        stats.completed(),
        Averages.round(stats.avgRating()),
        Averages.round(stats.avgQuizPercent()),
        stats.submissionsPending(),
        stats.submissionsGraded());
  }

  @Override
  @Transactional(readOnly = true)
  public List<TopStudent> topStudents(Long courseId, int limit) {
    requireTeacherOfCourse(courseId);
    Map<Long, String> names = new HashMap<>();
    Map<Long, Double> assignmentAverages = new HashMap<>();
    for (StudentAssignmentAverage row : queries.assignmentAverages(courseId)) {
      names.put(row.studentId(), row.name());
      assignmentAverages.put(row.studentId(), row.average());
    }
    Map<Long, List<Integer>> bestByStudent = new HashMap<>();
    for (StudentQuizBest row : queries.bestQuizScores(courseId)) {
      names.put(row.studentId(), row.name());
      bestByStudent
          .computeIfAbsent(row.studentId(), id -> new ArrayList<>())
          .add(row.bestPercent());
    }
    return names.entrySet().stream()
        .map(
            entry ->
                toTopStudent(
                    entry.getKey(),
                    entry.getValue(),
                    assignmentAverages.get(entry.getKey()),
                    Averages.mean(bestByStudent.get(entry.getKey()))))
        .sorted(
            Comparator.comparingDouble(TopStudent::overall)
                .reversed()
                .thenComparing(TopStudent::studentId))
        .limit(limit)
        .toList();
  }

  @Override
  @Transactional(readOnly = true)
  public StudentPerformance studentPerformance(Long studentId) {
    accessPolicy.requireSelfOrAdmin(studentId);
    if (!userRepository.existsById(studentId)) {
      throw new NotFoundException("User", studentId);
    }
    Map<Long, List<Integer>> bestByCourse = new TreeMap<>();
    for (CourseQuizBest row : queries.bestQuizScoresOfStudent(studentId)) {
      bestByCourse.computeIfAbsent(row.courseId(), id -> new ArrayList<>()).add(row.bestPercent());
    }
    List<CoursePerformance> courses =
        queries.coursePerformance(studentId).stream()
            .map(
                row ->
                    new CoursePerformance(
                        row.courseId(),
                        row.title(),
                        row.status(),
                        row.progressPercent(),
                        Averages.round(row.avgAssignmentPercent()),
                        Averages.round(Averages.mean(bestByCourse.get(row.courseId())))))
            .toList();
    return new StudentPerformance(studentId, courses);
  }

  private void requireTeacherOfCourse(Long courseId) {
    Course course = findOrThrow(courseRepository, courseId, "Course");
    accessPolicy.requireCourseTeacherOrAdmin(course);
  }

  /**
   * Вызывать только для студента, у которого есть оценка за задание или попытка теста: иначе {@code
   * overall} не из чего считать.
   */
  private static TopStudent toTopStudent(
      Long studentId, String name, Double assignmentAverage, Double quizAverage) {
    double overall = Averages.meanOfPresent(assignmentAverage, quizAverage);
    return new TopStudent(
        studentId,
        name,
        Averages.round(assignmentAverage),
        Averages.round(quizAverage),
        Averages.round(overall));
  }
}
