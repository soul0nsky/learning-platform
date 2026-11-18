package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import ru.mifi.learning.entity.QuizSubmission;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.event.QuizPassedEvent;

@RecordApplicationEvents
class QuizFlowIT extends QuizIntegrationTest {

  @Autowired ApplicationEvents events;

  private void take(User author, String body) throws Exception {
    mockMvc
        .perform(withJson(post("/api/quizzes/{id}/submissions", quizId), asUser(author), body))
        .andExpect(status().isCreated());
  }

  @Test
  @DisplayName("прохождение: попытка сохраняется с выбранными вариантами, баллами и событием")
  void takeQuiz_savesSubmissionWithSelectedOptions() throws Exception {
    // arrange
    Long right0 = correctOptionId(0);
    Long wrong1 = wrongOptionId(1);
    String body =
        answersBody(
            Map.of(
                questions.get(0).getId(), List.of(right0),
                questions.get(1).getId(), List.of(wrong1)));

    // act + assert: ответ API
    mockMvc
        .perform(withJson(post("/api/quizzes/{id}/submissions", quizId), asUser(student), body))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(student)))
        .andExpect(header().exists("Location"))
        .andExpect(jsonPath("$.attemptNo").value(1))
        .andExpect(jsonPath("$.score").value(1))
        .andExpect(jsonPath("$.maxScore").value(2))
        .andExpect(jsonPath("$.percent").value(50))
        .andExpect(jsonPath("$.passed").value(false))
        .andExpect(jsonPath("$.takenAt").exists());

    // assert: строка в базе и таблица связи с выбранными вариантами
    List<QuizSubmission> saved = quizSubmissionRepository.findAll();
    assertThat(saved).singleElement().satisfies(s -> assertThat(s.getAttemptNo()).isEqualTo(1));
    List<Long> selected =
        jdbcTemplate.queryForList(
            "select answer_option_id from quiz_submission_answers order by answer_option_id",
            Long.class);
    assertThat(selected).containsExactlyInAnyOrder(right0, wrong1);
    assertThat(events.stream(QuizPassedEvent.class)).isEmpty();
  }

  @Test
  @DisplayName("проходной балл набран: passed=true и одно событие QuizPassedEvent")
  void takeQuiz_allCorrect_passesAndPublishesEvent() throws Exception {
    // act
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(student), allCorrectBody()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.percent").value(100))
        .andExpect(jsonPath("$.passed").value(true));

    // assert
    assertThat(events.stream(QuizPassedEvent.class))
        .singleElement()
        .satisfies(
            event -> {
              assertThat(event.studentId()).isEqualTo(student.getId());
              assertThat(event.quizId()).isEqualTo(quizId);
            });
  }

  @Test
  @DisplayName("номер попытки растёт: вторая попытка получает attemptNo 2")
  void takeQuiz_secondTime_incrementsAttemptNo() throws Exception {
    // arrange
    take(student, allWrongBody());

    // act + assert
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(student), allCorrectBody()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.attemptNo").value(2));
  }

  @Test
  @DisplayName("лимит попыток исчерпан: 409 ATTEMPTS_EXCEEDED, новая попытка не сохраняется")
  void takeQuiz_attemptsExceeded_returns409() throws Exception {
    // arrange
    setMaxAttempts(1);
    take(student, allCorrectBody());

    // act + assert
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(student), allCorrectBody()))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ATTEMPTS_EXCEEDED"));
    assertThat(quizSubmissionRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("лимит считается на студента: у другого студента своя первая попытка")
  void takeQuiz_limitIsPerStudent_otherStudentCanTake() throws Exception {
    // arrange
    setMaxAttempts(1);
    take(student, allCorrectBody());
    User second = enrolledStudentOnCourse();

    // act + assert
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(second), allCorrectBody()))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.attemptNo").value(1));
  }

  @Test
  @DisplayName("результаты по тесту: преподаватель видит страницу попыток с именами студентов")
  void results_byQuiz_forTeacher() throws Exception {
    // arrange
    User second = enrolledStudentOnCourse();
    take(student, allCorrectBody());
    take(second, allWrongBody());

    // act + assert
    mockMvc
        .perform(get("/api/quizzes/{id}/submissions", quizId).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(
            jsonPath("$.content[*].studentName")
                .value(
                    org.hamcrest.Matchers.containsInAnyOrder(student.getName(), second.getName())))
        .andExpect(jsonPath("$.content[0].quizId").value(quizId));
    mockMvc
        .perform(get("/api/quizzes/{id}/submissions", quizId).with(asUser(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/quizzes/{id}/submissions", quizId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/quizzes/{id}/submissions", quizId).with(asUser(student)))
        .andExpect(status().isForbidden());
  }

  @Test
  @DisplayName("результаты по студенту: свои попытки видны, чужие нет, админ видит любые")
  void results_byStudent() throws Exception {
    // arrange
    take(student, allWrongBody());
    take(student, allCorrectBody());

    // act + assert
    mockMvc
        .perform(get("/api/users/{id}/quiz-submissions", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(jsonPath("$.content[0].attemptNo").value(2))
        .andExpect(jsonPath("$.content[0].studentId").value(student.getId()))
        .andExpect(jsonPath("$.content[1].passed").value(false));
    mockMvc
        .perform(get("/api/users/{id}/quiz-submissions", student.getId()).with(asUser(admin)))
        .andExpect(status().isOk());
    mockMvc
        .perform(get("/api/users/{id}/quiz-submissions", student.getId()).with(asUser(outsider)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/users/{id}/quiz-submissions", 99999).with(asUser(admin)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("студент без записи на курс и преподаватель пройти тест не могут: 403")
  void takeQuiz_notEnrolledOrNotStudent_returns403() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(outsider), allCorrectBody()))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId), asUser(teacher), allCorrectBody()))
        .andExpect(status().isForbidden());
    assertThat(quizSubmissionRepository.count()).isZero();
  }

  private User enrolledStudentOnCourse() {
    User user = saveUser(Role.STUDENT);
    enroll(user, course);
    return user;
  }
}
