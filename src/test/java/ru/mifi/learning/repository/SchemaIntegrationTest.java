package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.support.PostgresContainer;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class SchemaIntegrationTest implements PostgresContainer {

  private static final List<String> TABLES =
      List.of(
          "users",
          "profiles",
          "categories",
          "courses",
          "tags",
          "course_tag",
          "enrollments",
          "modules",
          "lessons",
          "assignments",
          "submissions",
          "quizzes",
          "questions",
          "answer_options",
          "quiz_submissions",
          "quiz_submission_answers",
          "course_reviews",
          "notifications",
          "lesson_progress",
          "certificates");

  private static final List<String> UNIQUE_NAMES =
      List.of(
          "uk_users_email",
          "uk_categories_name",
          "uk_tags_name",
          "uk_enrollment_student_course",
          "uk_submission_assignment_student",
          "uk_quiz_submission_attempt",
          "uk_course_review_student_course",
          "uk_lesson_progress_enrollment_lesson",
          "uk_certificates_code",
          // колонку внешнего ключа @OneToOne Hibernate помечает UNIQUE сам; именованный
          // @UniqueConstraint на той же колонке он отбрасывает, и имя даёт PostgreSQL
          "modules_quiz_id_key",
          "certificates_enrollment_id_key");

  private static final String FOREIGN_KEYS =
      """
      select tc.table_name || '.' || kcu.column_name as fk, rc.delete_rule as rule
        from information_schema.table_constraints tc
        join information_schema.referential_constraints rc
          on rc.constraint_name = tc.constraint_name and rc.constraint_schema = tc.constraint_schema
        join information_schema.key_column_usage kcu
          on kcu.constraint_name = tc.constraint_name and kcu.constraint_schema = tc.constraint_schema
       where tc.constraint_type = 'FOREIGN KEY' and tc.table_schema = 'public'
      """;

  @Autowired JdbcTemplate jdbc;

  @Test
  @DisplayName("схема содержит 20 таблиц: 18 сущностей и две таблицы связи")
  void allTablesCreated() {
    // act
    List<String> tables =
        jdbc.queryForList(
            "select table_name from information_schema.tables"
                + " where table_schema = 'public' and table_type = 'BASE TABLE'",
            String.class);

    // assert
    assertThat(tables).hasSize(20).containsExactlyInAnyOrderElementsOf(TABLES);
  }

  @Test
  @DisplayName("внешние ключи на месте, все 11 UNIQUE под именами из контракта, лишних UNIQUE нет")
  void foreignKeysAndUniqueConstraintsExist() {
    // act
    List<String> unique =
        jdbc.queryForList(
            "select constraint_name from information_schema.table_constraints"
                + " where table_schema = 'public' and constraint_type = 'UNIQUE'",
            String.class);
    Map<String, String> foreignKeys = foreignKeyRules();

    // assert
    assertThat(unique).containsExactlyInAnyOrderElementsOf(UNIQUE_NAMES);
    assertThat(foreignKeys)
        .containsKeys(
            "profiles.user_id",
            "courses.category_id",
            "courses.teacher_id",
            "enrollments.user_id",
            "enrollments.course_id",
            "modules.course_id",
            "modules.quiz_id",
            "lessons.module_id",
            "assignments.lesson_id",
            "submissions.assignment_id",
            "submissions.student_id",
            "questions.quiz_id",
            "answer_options.question_id",
            "quiz_submissions.quiz_id",
            "quiz_submissions.student_id",
            "course_reviews.course_id",
            "course_reviews.student_id",
            "notifications.user_id",
            "lesson_progress.enrollment_id",
            "lesson_progress.lesson_id",
            "certificates.enrollment_id",
            "course_tag.course_id",
            "course_tag.tag_id",
            "quiz_submission_answers.quiz_submission_id",
            "quiz_submission_answers.answer_option_id");
  }

  @Test
  @DisplayName("у внешних ключей, по которым идут выборки, есть индексы")
  void foreignKeyIndexesExist() {
    // act
    List<String> indexes =
        jdbc.queryForList(
            "select indexname from pg_indexes where schemaname = 'public' and indexname like 'ix_%'",
            String.class);

    // assert
    assertThat(indexes)
        .containsExactlyInAnyOrder(
            "ix_answer_options_question_id",
            "ix_assignments_lesson_id",
            "ix_courses_category_id",
            "ix_courses_teacher_id",
            "ix_course_tag_tag_id",
            "ix_modules_course_id",
            "ix_course_reviews_student_id",
            "ix_enrollments_course_id",
            "ix_lessons_module_id",
            "ix_lesson_progress_lesson_id",
            "ix_notifications_user_id",
            "ix_questions_quiz_id",
            "ix_quiz_submissions_student_id",
            "ix_quiz_submission_answers_answer_option_id",
            "ix_submissions_student_id");
  }

  @Test
  @DisplayName("ON DELETE CASCADE только у profiles, notifications и lesson_progress")
  void onDeleteCascadeForProfileNotificationProgress() {
    // act
    Map<String, String> rules = foreignKeyRules();

    // assert
    assertThat(rules)
        .containsEntry("profiles.user_id", "CASCADE")
        .containsEntry("notifications.user_id", "CASCADE")
        .containsEntry("lesson_progress.enrollment_id", "CASCADE");
    Map<String, String> others = new HashMap<>(rules);
    others
        .keySet()
        .removeAll(
            List.of("profiles.user_id", "notifications.user_id", "lesson_progress.enrollment_id"));
    assertThat(others.values()).isNotEmpty().doesNotContain("CASCADE");
  }

  @Test
  @DisplayName("Bean Validation перенесена в CHECK: rating 1..5, percent 0..100, enum-значения")
  void checkConstraintsFromBeanValidation() {
    // act
    Map<String, String> checks = new HashMap<>();
    jdbc.query(
        "select conname, pg_get_constraintdef(oid) as definition from pg_constraint"
            + " where contype = 'c' and connamespace = 'public'::regnamespace",
        rs -> {
          checks.put(rs.getString("conname"), rs.getString("definition"));
        });

    // assert
    assertThat(checks.get("course_reviews_rating_check"))
        .contains("rating")
        .contains("1")
        .contains("5");
    assertThat(checks.get("quiz_submissions_percent_check"))
        .contains("percent")
        .contains("0")
        .contains("100");
    assertThat(checks)
        .containsKeys(
            "users_role_check",
            "enrollments_status_check",
            "submissions_status_check",
            "questions_type_check",
            "notifications_type_check");
  }

  private Map<String, String> foreignKeyRules() {
    Map<String, String> rules = new HashMap<>();
    jdbc.query(
        FOREIGN_KEYS,
        rs -> {
          rules.put(rs.getString("fk"), rs.getString("rule"));
        });
    return rules;
  }
}
