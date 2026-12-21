package ru.mifi.learning.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import ru.mifi.learning.dto.CertificateResponse;
import ru.mifi.learning.entity.EnrollmentStatus;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.CertificateRepository;
import ru.mifi.learning.repository.EnrollmentRepository;
import ru.mifi.learning.repository.QuizSubmissionRepository;
import ru.mifi.learning.repository.SubmissionRepository;
import ru.mifi.learning.support.AbstractIntegrationTest;

@TestPropertySource(properties = {"app.seed.enabled=true", "app.seed.password=demo12345"})
class DemoDataSeederIT extends AbstractIntegrationTest {

  private static final int USERS = 7;
  private static final int COURSES = 3;

  @Autowired private DemoDataSeeder seeder;
  @Autowired private EnrollmentRepository enrollmentRepository;
  @Autowired private SubmissionRepository submissionRepository;
  @Autowired private QuizSubmissionRepository quizSubmissionRepository;
  @Autowired private CertificateRepository certificateRepository;

  /** Контекст при старте уже засеял базу, а предыдущий тест её очистил: начинаем с пустой. */
  @BeforeEach
  void emptyDatabase() {
    List<String> tables =
        jdbcTemplate.queryForList(
            "select quote_ident(tablename) from pg_tables where schemaname = 'public'",
            String.class);
    jdbcTemplate.execute(
        "TRUNCATE TABLE " + String.join(", ", tables) + " RESTART IDENTITY CASCADE");
  }

  @Test
  @DisplayName("сидер создаёт пользователей, курсы, обучение и сертификат student1")
  void run_createsDemoData() {
    // act
    seeder.run(null);

    // assert
    assertThat(userRepository.count()).isEqualTo(USERS);
    assertThat(userRepository.findByRole(Role.ADMIN, Pageable.unpaged())).hasSize(1);
    assertThat(userRepository.findByRole(Role.TEACHER, Pageable.unpaged())).hasSize(2);
    assertThat(courseRepository.count()).isEqualTo(COURSES);
    assertThat(profileRepository.count()).isEqualTo(USERS);
    assertThat(enrollmentRepository.count()).isEqualTo(4);
    assertThat(submissionRepository.count()).isEqualTo(3);
    assertThat(submissionRepository.findAll())
        .extracting(s -> s.getStatus().name())
        .containsExactlyInAnyOrder("GRADED", "SUBMITTED", "SUBMITTED");
    assertThat(submissionRepository.findAll()).filteredOn(s -> s.isLate()).hasSize(1);
    assertThat(quizSubmissionRepository.findAll())
        .extracting(q -> q.isPassed())
        .containsExactlyInAnyOrder(true, false);

    User student1 = userRepository.findByEmail("student1@demo.local").orElseThrow();
    List<CertificateResponse> certificates =
        certificateRepository.findAllByStudentId(student1.getId());
    assertThat(certificates).hasSize(1);
    assertThat(
            enrollmentRepository.findByStudentIdAndCourseId(
                student1.getId(), certificates.get(0).courseId()))
        .get()
        .extracting(e -> e.getStatus())
        .isEqualTo(EnrollmentStatus.COMPLETED);
    // Уведомления создал слушатель событий, потому что сидер работает через сервисы, как API.
    assertThat(
            jdbcTemplate.queryForList(
                "select type from notifications where user_id = ?", String.class, student1.getId()))
        .contains("ENROLLED", "SUBMISSION_GRADED", "CERTIFICATE_ISSUED");
  }

  @Test
  @DisplayName("повторный запуск не создаёт дублей")
  void runTwice_noDuplicates() {
    // arrange
    seeder.run(null);
    long enrollments = enrollmentRepository.count();
    long submissions = submissionRepository.count();

    // act
    seeder.run(null);

    // assert
    assertThat(userRepository.count()).isEqualTo(USERS);
    assertThat(courseRepository.count()).isEqualTo(COURSES);
    assertThat(enrollmentRepository.count()).isEqualTo(enrollments);
    assertThat(submissionRepository.count()).isEqualTo(submissions);
    assertThat(certificateRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("демо-студент входит с паролем из настроек")
  void login_demoStudent_returnsToken() throws Exception {
    // arrange
    seeder.run(null);

    // act + assert
    mockMvc
        .perform(
            post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"student1@demo.local\",\"password\":\"demo12345\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.accessToken").isNotEmpty());
  }
}
