package ru.mifi.learning.repository;

import java.util.Collection;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.dto.CourseOfStudent;
import ru.mifi.learning.dto.StudentInCourse;
import ru.mifi.learning.entity.Enrollment;
import ru.mifi.learning.entity.EnrollmentStatus;

public interface EnrollmentRepository extends JpaRepository<Enrollment, Long> {

  boolean existsByStudentIdAndCourseId(Long studentId, Long courseId);

  Optional<Enrollment> findByStudentIdAndCourseId(Long studentId, Long courseId);

  /** Студенты курса: пользователь грузится сразу. */
  @EntityGraph(attributePaths = {"student"})
  Page<Enrollment> findByCourseId(Long courseId, Pageable pageable);

  /** Курсы студента: курс грузится сразу. */
  @EntityGraph(attributePaths = {"course"})
  Page<Enrollment> findByStudentId(Long studentId, Pageable pageable);

  boolean existsByCourseId(Long courseId);

  boolean existsByStudentId(Long studentId);

  /** Запись с курсом и его преподавателем: для проверки прав без дополнительных запросов. */
  @EntityGraph(attributePaths = {"course", "course.teacher"})
  Optional<Enrollment> findWithCourseById(Long id);

  /**
   * Студенты курса с процентом прогресса: счётчики считаются подзапросами в том же SELECT, сущности
   * не загружаются, дополнительных запросов на строку нет.
   */
  @Query(
      value =
          "select new ru.mifi.learning.dto.StudentInCourse(s.id, s.name, s.email, e.status,"
              + " e.enrolledAt,"
              + " (select count(lp) from LessonProgress lp where lp.enrollment.id = e.id),"
              + " (select count(l) from Lesson l where l.module.course.id = :courseId))"
              + " from Enrollment e join e.student s where e.course.id = :courseId"
              + " order by e.enrolledAt, e.id",
      countQuery = "select count(e) from Enrollment e where e.course.id = :courseId")
  Page<StudentInCourse> findStudentsOfCourse(@Param("courseId") Long courseId, Pageable pageable);

  /** Курсы студента с процентом прогресса, по тому же принципу, что и список студентов. */
  @Query(
      value =
          "select new ru.mifi.learning.dto.CourseOfStudent(c.id, c.title, e.status, e.enrolledAt,"
              + " (select count(lp) from LessonProgress lp where lp.enrollment.id = e.id),"
              + " (select count(l) from Lesson l where l.module.course.id = c.id))"
              + " from Enrollment e join e.course c"
              + " where e.student.id = :studentId and e.status in :statuses"
              + " order by e.enrolledAt desc, e.id desc",
      countQuery =
          "select count(e) from Enrollment e"
              + " where e.student.id = :studentId and e.status in :statuses")
  Page<CourseOfStudent> findCoursesOfStudent(
      @Param("studentId") Long studentId,
      @Param("statuses") Collection<EnrollmentStatus> statuses,
      Pageable pageable);
}
