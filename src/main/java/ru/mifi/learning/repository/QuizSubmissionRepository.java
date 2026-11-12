package ru.mifi.learning.repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.mifi.learning.entity.QuizSubmission;

public interface QuizSubmissionRepository extends JpaRepository<QuizSubmission, Long> {

  long countByQuizIdAndStudentId(Long quizId, Long studentId);

  @EntityGraph(attributePaths = {"student"})
  List<QuizSubmission> findByQuizIdOrderByTakenAtDesc(Long quizId);

  @EntityGraph(attributePaths = {"quiz"})
  List<QuizSubmission> findByStudentIdOrderByTakenAtDesc(Long studentId);

  /** Страница попыток теста; студент грузится тем же запросом, без N+1. */
  @EntityGraph(attributePaths = {"student"})
  Page<QuizSubmission> findByQuizId(Long quizId, Pageable pageable);

  /** Страница попыток студента; тест и студент грузятся тем же запросом. */
  @EntityGraph(attributePaths = {"quiz", "student"})
  Page<QuizSubmission> findByStudentId(Long studentId, Pageable pageable);

  boolean existsByStudentId(Long studentId);

  boolean existsByQuizId(Long quizId);

  /** Есть ли попытки теста этого модуля; связь модуля с тестом хранится в модуле. */
  @Query(
      "select count(qs) > 0 from QuizSubmission qs"
          + " where qs.quiz.id in (select m.quiz.id from CourseModule m where m.id = :moduleId)")
  boolean existsByModuleId(@Param("moduleId") Long moduleId);

  /** Попытки тестов любого модуля курса. */
  @Query(
      "select count(qs) > 0 from QuizSubmission qs"
          + " where qs.quiz.id in (select m.quiz.id from CourseModule m where m.course.id = :courseId)")
  boolean existsByCourseId(@Param("courseId") Long courseId);

  /** Лучший процент студента по каждому тесту курса, к которому у него есть попытки. */
  @Query(
      "select max(qs.percent) from QuizSubmission qs where qs.student.id = :studentId"
          + " and qs.quiz.id in (select m.quiz.id from CourseModule m where m.course.id = :courseId)"
          + " group by qs.quiz.id")
  List<Integer> findBestPercentsByStudentAndCourse(
      @Param("studentId") Long studentId, @Param("courseId") Long courseId);
}
