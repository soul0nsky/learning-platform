package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class QuizControllerIT extends QuizIntegrationTest {

  private static final String QUIZ_BODY =
      "{\"title\":\"Final\",\"timeLimitMinutes\":30,\"passingScorePercent\":70,\"maxAttempts\":3}";
  private static final String MULTIPLE_QUESTION =
      """
      {"text":"Pick two","type":"MULTIPLE_CHOICE","points":2,"options":[
        {"text":"a","correct":true},{"text":"b","correct":true},{"text":"c","correct":false}]}""";

  // ---------- чтение ----------

  @Test
  @DisplayName("студент курса получает тест без поля correct ни в одном варианте")
  void getQuiz_asStudent_hidesCorrectFlag() throws Exception {
    mockMvc
        .perform(get("/api/quizzes/{id}", quizId).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.questions", hasSize(2)))
        .andExpect(jsonPath("$.questions[0].options", hasSize(2)))
        .andExpect(jsonPath("$.questions[1].options", hasSize(2)))
        .andExpect(jsonPath("$.questions[0].options[0].text").value("right"))
        .andExpect(jsonPath("$.questions[0].options[0].correct").doesNotExist())
        .andExpect(jsonPath("$.questions[1].options[1].correct").doesNotExist())
        .andExpect(content().string(not(containsString("correct"))));
  }

  @Test
  @DisplayName(
      "преподаватель курса и админ получают тест с признаком correct; вопросы не задваиваются")
  void getQuiz_asTeacherOrAdmin_showsCorrectFlag() throws Exception {
    mockMvc
        .perform(get("/api/quizzes/{id}", quizId).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.moduleId").value(moduleWithQuizId))
        .andExpect(jsonPath("$.questions", hasSize(2)))
        .andExpect(jsonPath("$.questions[0].options", hasSize(2)))
        .andExpect(jsonPath("$.questions[0].options[0].correct").value(true))
        .andExpect(jsonPath("$.questions[0].options[1].correct").value(false));
    mockMvc
        .perform(get("/api/quizzes/{id}", quizId).with(asUser(admin)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.questions[1].options[0].correct").value(true));
  }

  @Test
  @DisplayName("чтение теста: не записан и чужой преподаватель 403, нет теста 404, без токена 401")
  void getQuiz_forbiddenUnknownOrAnonymous_returnsErrors() throws Exception {
    mockMvc
        .perform(get("/api/quizzes/{id}", quizId).with(asUser(outsider)))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    mockMvc
        .perform(get("/api/quizzes/{id}", quizId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/quizzes/{id}", 99999).with(asUser(student)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("QUIZ_NOT_FOUND"));
    mockMvc.perform(get("/api/quizzes/{id}", quizId)).andExpect(status().isUnauthorized());
  }

  // ---------- параметры теста ----------

  @Test
  @DisplayName("PUT: у модуля без теста 201 с Location, повторный PUT заменяет параметры, 200")
  void putQuiz_createsThenReplaces() throws Exception {
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId), asUser(teacher), QUIZ_BODY))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", containsString("/api/quizzes/")))
        .andExpect(jsonPath("$.moduleId").value(moduleWithoutQuizId))
        .andExpect(jsonPath("$.title").value("Final"))
        .andExpect(jsonPath("$.passingScorePercent").value(70))
        .andExpect(jsonPath("$.maxAttempts").value(3))
        .andExpect(jsonPath("$.questions", hasSize(0)));

    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId),
                asUser(admin),
                "{\"title\":\"Renamed\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Renamed"))
        .andExpect(jsonPath("$.passingScorePercent").value(60))
        .andExpect(jsonPath("$.maxAttempts").doesNotExist());
    assertThat(quizRepository.count()).isEqualTo(2);
  }

  @Test
  @DisplayName("PUT поверх теста с вопросами: параметры заменены, вопросы с вариантами на месте")
  void putQuiz_existingQuiz_keepsQuestions() throws Exception {
    mockMvc
        .perform(
            withJson(put("/api/modules/{id}/quiz", moduleWithQuizId), asUser(teacher), QUIZ_BODY))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(quizId))
        .andExpect(jsonPath("$.questions", hasSize(2)))
        .andExpect(jsonPath("$.questions[0].options", hasSize(2)));
  }

  @Test
  @DisplayName("PUT после попыток: смена порога или лимита 409 QUIZ_LOCKED, смена названия 200")
  void putQuiz_afterAttempts_locksRulesButNotTitle() throws Exception {
    mockMvc
        .perform(
            withJson(put("/api/modules/{id}/quiz", moduleWithQuizId), asUser(teacher), QUIZ_BODY))
        .andExpect(status().isOk());
    saveAttempt(student);

    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithQuizId),
                asUser(teacher),
                QUIZ_BODY.replace("\"passingScorePercent\":70", "\"passingScorePercent\":100")))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("QUIZ_LOCKED"));
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithQuizId),
                asUser(teacher),
                QUIZ_BODY.replace("Final", "Final v2")))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.title").value("Final v2"));
  }

  @Test
  @DisplayName(
      "PUT: невалидное тело 400 с fieldErrors, студент и чужой преподаватель 403, нет модуля 404, аноним 401")
  void putQuiz_invalidForbiddenUnknown_returnsErrors() throws Exception {
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId),
                asUser(teacher),
                "{\"title\":\"\",\"passingScorePercent\":101,\"maxAttempts\":0}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("title")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("passingScorePercent")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("maxAttempts")));
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId), asUser(student), QUIZ_BODY))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId),
                asUser(otherTeacher),
                QUIZ_BODY))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_COURSE_TEACHER"));
    mockMvc
        .perform(withJson(put("/api/modules/{id}/quiz", 99999), asUser(teacher), QUIZ_BODY))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            put("/api/modules/{id}/quiz", moduleWithoutQuizId)
                .contentType("application/json")
                .content(QUIZ_BODY))
        .andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("удаление теста без попыток: 204, вопросы и варианты удалены каскадом")
  void deleteQuiz_withoutAttempts_removesQuizWithQuestions() throws Exception {
    mockMvc
        .perform(delete("/api/modules/{id}/quiz", moduleWithQuizId).with(asUser(teacher)))
        .andExpect(status().isNoContent());

    assertThat(quizRepository.count()).isZero();
    assertThat(questionRepository.count()).isZero();
    assertThat(jdbcTemplate.queryForObject("select count(*) from answer_options", Long.class))
        .isZero();
    mockMvc
        .perform(delete("/api/modules/{id}/quiz", moduleWithQuizId).with(asUser(teacher)))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("удаление теста с попытками: 409 QUIZ_LOCKED, тест на месте")
  void deleteQuiz_afterAttempts_returns409QuizLocked() throws Exception {
    saveAttempt(student);

    mockMvc
        .perform(delete("/api/modules/{id}/quiz", moduleWithQuizId).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("QUIZ_LOCKED"));
    assertThat(quizRepository.count()).isEqualTo(1);
  }

  // ---------- вопросы ----------

  @Test
  @DisplayName(
      "добавление вопроса с вариантами одним телом: 201, Location, позиции вариантов по порядку")
  void addQuestion_validMultipleChoice_returns201() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", quizId), asUser(teacher), MULTIPLE_QUESTION))
        .andExpect(status().isCreated())
        .andDo(locationOpens(asUser(teacher)))
        .andExpect(header().string("Location", containsString("/api/questions/")))
        .andExpect(jsonPath("$.type").value("MULTIPLE_CHOICE"))
        .andExpect(jsonPath("$.points").value(2))
        .andExpect(jsonPath("$.position").value(2))
        .andExpect(jsonPath("$.options", hasSize(3)))
        .andExpect(jsonPath("$.options[2].position").value(2))
        .andExpect(jsonPath("$.options[0].correct").value(true));
    assertThat(questionRepository.findByQuizIdOrderByPositionAscIdAsc(quizId)).hasSize(3);
  }

  @Test
  @DisplayName(
      "вопрос без верного варианта или с двумя верными при одном ответе: 400 INVALID_QUESTION")
  void addQuestion_invalidShape_returns400InvalidQuestion() throws Exception {
    String noCorrect =
        "{\"text\":\"q\",\"type\":\"SINGLE_CHOICE\",\"options\":[{\"text\":\"a\",\"correct\":false}]}";
    String twoCorrectForSingle =
        "{\"text\":\"q\",\"type\":\"SINGLE_CHOICE\",\"options\":["
            + "{\"text\":\"a\",\"correct\":true},{\"text\":\"b\",\"correct\":true}]}";

    mockMvc
        .perform(withJson(post("/api/quizzes/{id}/questions", quizId), asUser(teacher), noCorrect))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_QUESTION"));
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", quizId), asUser(teacher), twoCorrectForSingle))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_QUESTION"));
    assertThat(questionRepository.count()).isEqualTo(2);
  }

  @Test
  @DisplayName(
      "вопрос: пустые варианты и нулевые баллы 400 VALIDATION_FAILED, студент 403, нет теста 404")
  void addQuestion_invalidForbiddenUnknown_returnsErrors() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", quizId),
                asUser(teacher),
                "{\"text\":\"q\",\"type\":\"SINGLE_CHOICE\",\"points\":0,\"options\":[]}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("VALIDATION_FAILED"))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("options")))
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("points")));
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", quizId), asUser(student), MULTIPLE_QUESTION))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", quizId),
                asUser(otherTeacher),
                MULTIPLE_QUESTION))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", 99999), asUser(teacher), MULTIPLE_QUESTION))
        .andExpect(status().isNotFound());
  }

  @Test
  @DisplayName("добавление вопроса после попытки: 409 QUIZ_LOCKED")
  void addQuestion_afterAttempt_returns409QuizLocked() throws Exception {
    saveAttempt(student);

    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", quizId), asUser(teacher), MULTIPLE_QUESTION))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("QUIZ_LOCKED"));
  }

  @Test
  @DisplayName("PATCH вопроса: текст, баллы и варианты заменяются целиком, 200")
  void patchQuestion_replacesTextAndOptions() throws Exception {
    Long questionId = questions.get(0).getId();

    mockMvc
        .perform(
            withJson(
                patch("/api/questions/{id}", questionId),
                asUser(teacher),
                "{\"text\":\"New\",\"points\":5,\"options\":[{\"text\":\"x\",\"correct\":false},"
                    + "{\"text\":\"y\",\"correct\":true},{\"text\":\"z\",\"correct\":false}]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.text").value("New"))
        .andExpect(jsonPath("$.points").value(5))
        .andExpect(jsonPath("$.options", hasSize(3)))
        .andExpect(jsonPath("$.options[1].text").value("y"));
    assertThat(jdbcTemplate.queryForObject("select count(*) from answer_options", Long.class))
        .isEqualTo(5);
  }

  @Test
  @DisplayName(
      "PATCH: смена типа на MULTIPLE без правки вариантов допустима, на SINGLE при двух верных 400")
  void patchQuestion_resultingShapeIsValidated() throws Exception {
    Long questionId = questions.get(0).getId();
    mockMvc
        .perform(
            withJson(
                patch("/api/questions/{id}", questionId),
                asUser(teacher),
                "{\"type\":\"MULTIPLE_CHOICE\",\"options\":[{\"text\":\"a\",\"correct\":true},"
                    + "{\"text\":\"b\",\"correct\":true}]}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.type").value("MULTIPLE_CHOICE"));

    mockMvc
        .perform(
            withJson(
                patch("/api/questions/{id}", questionId),
                asUser(teacher),
                "{\"type\":\"SINGLE_CHOICE\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_QUESTION"));
  }

  @Test
  @DisplayName("правка вопроса после попытки: 409 QUIZ_LOCKED, вопрос не изменился")
  void patchQuestion_afterAttempt_returns409QuizLocked() throws Exception {
    saveAttempt(student);
    Long questionId = questions.get(0).getId();

    mockMvc
        .perform(
            withJson(
                patch("/api/questions/{id}", questionId), asUser(teacher), "{\"text\":\"New\"}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("QUIZ_LOCKED"));
    assertThat(questionRepository.findById(questionId).orElseThrow().getText())
        .isEqualTo("Question 0");
  }

  @Test
  @DisplayName("PATCH и DELETE вопроса: нет вопроса 404, студент 403, аноним 401")
  void questionEndpoints_unknownForbiddenOrAnonymous_returnErrors() throws Exception {
    Long questionId = questions.get(0).getId();
    mockMvc
        .perform(withJson(patch("/api/questions/{id}", 99999), asUser(teacher), "{\"text\":\"x\"}"))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            withJson(patch("/api/questions/{id}", questionId), asUser(student), "{\"text\":\"x\"}"))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/questions/{id}", questionId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden());
    mockMvc.perform(delete("/api/questions/{id}", questionId)).andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            withJson(patch("/api/questions/{id}", questionId), asUser(teacher), "{\"text\":\" \"}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("удаление вопроса без попыток: 204, варианты удалены, второй вопрос на месте")
  void deleteQuestion_withoutAttempts_returns204() throws Exception {
    mockMvc
        .perform(delete("/api/questions/{id}", questions.get(0).getId()).with(asUser(teacher)))
        .andExpect(status().isNoContent());

    assertThat(questionRepository.count()).isEqualTo(1);
    assertThat(jdbcTemplate.queryForObject("select count(*) from answer_options", Long.class))
        .isEqualTo(2);
  }

  @Test
  @DisplayName("удаление вопроса после попытки: 409 QUIZ_LOCKED")
  void deleteQuestion_afterAttempt_returns409QuizLocked() throws Exception {
    saveAttempt(student);

    mockMvc
        .perform(delete("/api/questions/{id}", questions.get(0).getId()).with(asUser(admin)))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("QUIZ_LOCKED"));
    assertThat(questionRepository.count()).isEqualTo(2);
  }

  // ---------- прохождение: чужие вопросы и варианты ----------

  @Test
  @DisplayName("вариант другого вопроса того же теста: 400 INVALID_ANSWER, попытка не сохранена")
  void takeQuiz_optionOfAnotherQuestion_returns400() throws Exception {
    String body = answersBody(Map.of(questions.get(0).getId(), List.of(correctOptionId(1))));

    mockMvc
        .perform(withJson(post("/api/quizzes/{id}/submissions", quizId), asUser(student), body))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_ANSWER"));
    assertThat(quizSubmissionRepository.count()).isZero();
  }

  @Test
  @DisplayName("вопрос или вариант из другого теста, несуществующий вопрос: 400 INVALID_ANSWER")
  void takeQuiz_questionOrOptionFromAnotherQuiz_returns400() throws Exception {
    // arrange: второй тест в другом модуле
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId), asUser(teacher), QUIZ_BODY))
        .andExpect(status().isCreated());
    Long otherQuizId =
        moduleRepository
            .findWithCourseAndQuizById(moduleWithoutQuizId)
            .orElseThrow()
            .getQuiz()
            .getId();
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/questions", otherQuizId),
                asUser(teacher),
                MULTIPLE_QUESTION))
        .andExpect(status().isCreated());
    var foreign = questionRepository.findByQuizIdOrderByPositionAscIdAsc(otherQuizId).get(0);

    // act + assert: вопрос другого теста
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId),
                asUser(student),
                answersBody(Map.of(foreign.getId(), List.of(foreign.getOptions().get(0).getId())))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.error").value("INVALID_ANSWER"));
    // вариант другого теста под вопросом этого
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId),
                asUser(student),
                answersBody(
                    Map.of(
                        questions.get(0).getId(), List.of(foreign.getOptions().get(0).getId())))))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", quizId),
                asUser(student),
                answersBody(Map.of(88888L, List.of(1L)))))
        .andExpect(status().isBadRequest());
    assertThat(quizSubmissionRepository.count()).isZero();
  }

  @Test
  @DisplayName(
      "прохождение: без поля answers 400, нет теста 404, тест без вопросов 409, аноним 401")
  void takeQuiz_invalidUnknownEmptyOrAnonymous_returnsErrors() throws Exception {
    mockMvc
        .perform(withJson(post("/api/quizzes/{id}/submissions", quizId), asUser(student), "{}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("answers")));
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", 99999), asUser(student), allCorrectBody()))
        .andExpect(status().isNotFound());
    mockMvc
        .perform(
            post("/api/quizzes/{id}/submissions", quizId)
                .contentType("application/json")
                .content(allCorrectBody()))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(
            withJson(
                put("/api/modules/{id}/quiz", moduleWithoutQuizId), asUser(teacher), QUIZ_BODY))
        .andExpect(status().isCreated());
    Long emptyQuizId =
        moduleRepository
            .findWithCourseAndQuizById(moduleWithoutQuizId)
            .orElseThrow()
            .getQuiz()
            .getId();
    mockMvc
        .perform(
            withJson(
                post("/api/quizzes/{id}/submissions", emptyQuizId),
                asUser(student),
                "{\"answers\":{}}"))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("QUIZ_EMPTY"));
  }

  @Test
  @DisplayName(
      "GET вопроса с верными ответами: преподаватель 200, студент и чужой преподаватель 403, нет 404")
  void getQuestion_onlyCourseTeacher() throws Exception {
    Long questionId = questions.get(0).getId();
    mockMvc
        .perform(get("/api/questions/{id}", questionId).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.options[0].correct").exists());
    mockMvc
        .perform(get("/api/questions/{id}", questionId).with(asUser(student)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/questions/{id}", questionId).with(asUser(otherTeacher)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(get("/api/questions/{id}", 999_999).with(asUser(teacher)))
        .andExpect(status().isNotFound());
  }
}
