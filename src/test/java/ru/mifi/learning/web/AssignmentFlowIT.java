package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import org.springframework.test.web.servlet.MvcResult;
import ru.mifi.learning.event.AssignmentCreatedEvent;
import ru.mifi.learning.event.SubmissionGradedEvent;

@RecordApplicationEvents
class AssignmentFlowIT extends AssignmentIntegrationTest {

  @Autowired ApplicationEvents events;

  @Test
  @DisplayName(
      "сквозной сценарий: преподаватель создаёт задание, студент сдаёт, преподаватель оценивает, студент видит оценку")
  void teacherCreates_studentSubmits_teacherGrades_studentSeesScore() throws Exception {
    // arrange
    String dueDate = Instant.now().plusSeconds(86400).toString();

    // act + assert: создание задания
    MvcResult created =
        mockMvc
            .perform(
                withJson(
                    post("/api/lessons/{id}/assignments", lessonId),
                    asUser(teacher),
                    "{\"title\":\"Essay\",\"dueDate\":\"" + dueDate + "\",\"maxScore\":50}"))
            .andExpect(status().isCreated())
            .andReturn();
    long newAssignmentId = idOf(created);
    assertThat(events.stream(AssignmentCreatedEvent.class))
        .singleElement()
        .satisfies(
            event -> {
              assertThat(event.assignmentId()).isEqualTo(newAssignmentId);
              assertThat(event.courseId()).isEqualTo(course.getId());
            });
    mockMvc
        .perform(get("/api/assignments/{id}", newAssignmentId).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.maxScore").value(50));

    // act + assert: сдача
    MvcResult submitted =
        mockMvc
            .perform(
                withJson(
                    post("/api/assignments/{id}/submissions", newAssignmentId),
                    asUser(student),
                    "{\"content\":\"my essay\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.late").value(false))
            .andExpect(jsonPath("$.status").value("SUBMITTED"))
            .andReturn();
    long submissionId = idOf(submitted);
    mockMvc
        .perform(get("/api/assignments/{id}/submissions", newAssignmentId).with(asUser(teacher)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].id").value(submissionId));

    // act + assert: оценка
    mockMvc
        .perform(
            withJson(
                patch("/api/submissions/{id}", submissionId),
                asUser(teacher),
                "{\"score\":45,\"feedback\":\"Well done\"}"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("GRADED"));
    assertThat(events.stream(SubmissionGradedEvent.class))
        .singleElement()
        .satisfies(
            event -> {
              assertThat(event.submissionId()).isEqualTo(submissionId);
              assertThat(event.studentId()).isEqualTo(student.getId());
            });

    // assert: студент видит оценку
    mockMvc
        .perform(get("/api/users/{id}/submissions", student.getId()).with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.content", hasSize(1)))
        .andExpect(jsonPath("$.content[0].score").value(45))
        .andExpect(jsonPath("$.content[0].feedback").value("Well done"))
        .andExpect(jsonPath("$.content[0].status").value("GRADED"))
        .andExpect(jsonPath("$.content[0].assignmentTitle").value("Essay"));
  }
}
