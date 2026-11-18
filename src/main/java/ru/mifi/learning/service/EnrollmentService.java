package ru.mifi.learning.service;

import org.springframework.data.domain.Pageable;
import ru.mifi.learning.dto.CourseOfStudent;
import ru.mifi.learning.dto.EnrollmentResponse;
import ru.mifi.learning.dto.PageResponse;
import ru.mifi.learning.dto.StudentInCourse;
import ru.mifi.learning.entity.EnrollmentStatus;

public interface EnrollmentService {

  /**
   * Записывает студента на курс. Студент записывает себя ({@code studentId} пуст или свой),
   * администратор обязан указать студента.
   *
   * @param studentId студент из тела запроса, может быть {@code null}
   */
  EnrollmentResponse enrollStudent(Long courseId, Long studentId);

  /** Запись студента на курс: видят сам студент, преподаватель курса и администратор. */
  EnrollmentResponse get(Long courseId, Long studentId);

  /** Отписка: студент отписывает себя, преподаватель курса и администратор любого. */
  void unenroll(Long courseId, Long studentId);

  /** Студенты курса с прогрессом (преподаватель курса, администратор). */
  PageResponse<StudentInCourse> students(Long courseId, Pageable pageable);

  /** Курсы студента с прогрессом; при {@code status == null} все записи. */
  PageResponse<CourseOfStudent> coursesOf(
      Long studentId, EnrollmentStatus status, Pageable pageable);
}
