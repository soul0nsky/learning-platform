package ru.mifi.learning.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.List;
import org.springframework.stereotype.Repository;
import ru.mifi.learning.dto.CoursePerformance;
import ru.mifi.learning.dto.CourseQuizBest;
import ru.mifi.learning.dto.CourseStats;
import ru.mifi.learning.dto.StudentAssignmentAverage;
import ru.mifi.learning.dto.StudentQuizBest;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.SubmissionStatus;

/**
 * Агрегаты для аналитики: только {@code select new}, сущности не загружаются. Каждый метод
 * выполняет один SQL-запрос; то, что JPQL не выражает (среднее от максимумов), досчитывает сервис.
 */
@Repository
public class AnalyticsQueries {

  private static final String COURSE_OF_ASSIGNMENT = "a.lesson.module.course.id";
  private static final String ASSIGNMENT_PERCENT = "s.score * 100.0 / a.maxScore";

  @PersistenceContext private EntityManager entityManager;

  /** Статистика курса одним запросом: каждый показатель считается подзапросом в SELECT. */
  public CourseStats courseStats(Long courseId) {
    return entityManager
        .createQuery(
            "select new ru.mifi.learning.dto.CourseStats("
                + " (select count(e) from Enrollment e where e.course.id = c.id),"
                + " (select count(e) from Enrollment e"
                + "   where e.course.id = c.id and e.status = :completed),"
                + " (select avg(r.rating) from CourseReview r where r.course.id = c.id and "
                + enrolled("r.student", "c.id")
                + "),"
                + " (select avg(qs.percent) from QuizSubmission qs"
                + "   where qs.quiz.id in"
                + "   (select m.quiz.id from CourseModule m where m.course.id = c.id)"
                + "   and "
                + enrolled("qs.student", "c.id")
                + "),"
                + " (select count(s) from Submission s join s.assignment a"
                + "   where s.status = :submitted and "
                + COURSE_OF_ASSIGNMENT
                + " = c.id and "
                + enrolled("s.student", "c.id")
                + "),"
                + " (select count(s) from Submission s join s.assignment a"
                + "   where s.status = :graded and "
                + COURSE_OF_ASSIGNMENT
                + " = c.id and "
                + enrolled("s.student", "c.id")
                + "))"
                + " from Course c where c.id = :courseId",
            CourseStats.class)
        .setParameter("completed", EnrollmentStatus.COMPLETED)
        .setParameter("submitted", SubmissionStatus.SUBMITTED)
        .setParameter("graded", SubmissionStatus.GRADED)
        .setParameter("courseId", courseId)
        .getSingleResult();
  }

  /** Средний процент по оценённым решениям заданий курса, по студентам. */
  public List<StudentAssignmentAverage> assignmentAverages(Long courseId) {
    return entityManager
        .createQuery(
            "select new ru.mifi.learning.dto.StudentAssignmentAverage("
                + " u.id, u.name, avg("
                + ASSIGNMENT_PERCENT
                + "))"
                + " from Submission s join s.assignment a join s.student u"
                + " where s.status = :graded and "
                + COURSE_OF_ASSIGNMENT
                + " = :courseId and "
                + enrolled("u", ":courseId")
                + " group by u.id, u.name",
            StudentAssignmentAverage.class)
        .setParameter("graded", SubmissionStatus.GRADED)
        .setParameter("courseId", courseId)
        .getResultList();
  }

  /** Лучший результат каждого студента в каждом тесте курса. */
  public List<StudentQuizBest> bestQuizScores(Long courseId) {
    return entityManager
        .createQuery(
            "select new ru.mifi.learning.dto.StudentQuizBest(u.id, u.name, q.id, max(qs.percent))"
                + " from QuizSubmission qs join qs.student u join qs.quiz q"
                + " where q.id in (select m.quiz.id from CourseModule m where m.course.id = :courseId)"
                + " and "
                + enrolled("u", ":courseId")
                + " group by u.id, u.name, q.id",
            StudentQuizBest.class)
        .setParameter("courseId", courseId)
        .getResultList();
  }

  /**
   * Курсы студента с прогрессом и средним по заданиям: счётчики и среднее считаются подзапросами в
   * SELECT, дополнительных запросов на курс нет.
   */
  public List<CoursePerformance> coursePerformance(Long studentId) {
    return entityManager
        .createQuery(
            "select new ru.mifi.learning.dto.CoursePerformance(c.id, c.title, e.status,"
                + " (select count(lp) from LessonProgress lp where lp.enrollment.id = e.id),"
                + " (select count(l) from Lesson l where l.module.course.id = c.id),"
                + " (select avg("
                + ASSIGNMENT_PERCENT
                + ") from Submission s join s.assignment a"
                + "   where s.student.id = e.student.id and s.status = :graded and "
                + COURSE_OF_ASSIGNMENT
                + " = c.id))"
                + " from Enrollment e join e.course c where e.student.id = :studentId"
                + " order by e.enrolledAt desc, e.id desc",
            CoursePerformance.class)
        .setParameter("graded", SubmissionStatus.GRADED)
        .setParameter("studentId", studentId)
        .getResultList();
  }

  /** Лучший результат студента в каждом тесте каждого курса. */
  public List<CourseQuizBest> bestQuizScoresOfStudent(Long studentId) {
    return entityManager
        .createQuery(
            "select new ru.mifi.learning.dto.CourseQuizBest(m.course.id, q.id, max(qs.percent))"
                + " from QuizSubmission qs join qs.quiz q, CourseModule m"
                + " where m.quiz = q and qs.student.id = :studentId"
                + " group by m.course.id, q.id",
            CourseQuizBest.class)
        .setParameter("studentId", studentId)
        .getResultList();
  }

  /**
   * Условие «студент сейчас записан на курс»: после отписки его решения и попытки остаются в базе,
   * но в аналитику курса не попадают.
   */
  private static String enrolled(String student, String course) {
    return "exists (select en.id from Enrollment en where en.student.id = "
        + student
        + ".id and en.course.id = "
        + course
        + ")";
  }
}
