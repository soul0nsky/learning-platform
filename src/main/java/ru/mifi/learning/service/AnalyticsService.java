package ru.mifi.learning.service;

import java.util.List;
import ru.mifi.learning.dto.CourseStats;
import ru.mifi.learning.dto.StudentPerformance;
import ru.mifi.learning.dto.TopStudent;

public interface AnalyticsService {

  /** Статистика курса: преподаватель курса или администратор. */
  CourseStats courseStats(Long courseId);

  /** Лучшие студенты курса по среднему проценту (задания и лучшие попытки тестов). */
  List<TopStudent> topStudents(Long courseId, int limit);

  /** Успеваемость студента по всем курсам: сам студент или администратор. */
  StudentPerformance studentPerformance(Long studentId);
}
