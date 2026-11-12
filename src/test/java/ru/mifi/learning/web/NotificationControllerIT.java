package ru.mifi.learning.web;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.mifi.learning.entity.Notification;
import ru.mifi.learning.entity.NotificationType;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.NotificationRepository;

class NotificationControllerIT extends CourseContentIntegrationTest {

  @Autowired NotificationRepository notificationRepository;

  private Notification save(User recipient, String message) {
    return notificationRepository.save(
        new Notification(recipient, NotificationType.ENROLLED, message));
  }

  @Test
  @DisplayName("список: только свои уведомления, новые сверху")
  void list_onlyOwn_newestFirst() throws Exception {
    // arrange
    save(student, "first");
    save(teacher, "foreign");
    save(student, "second");

    // act + assert
    mockMvc
        .perform(get("/api/users/me/notifications").with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content", hasSize(2)))
        .andExpect(jsonPath("$.content[0].message").value("second"))
        .andExpect(jsonPath("$.content[1].message").value("first"))
        .andExpect(jsonPath("$.content[0].type").value("ENROLLED"))
        .andExpect(jsonPath("$.content[0].read").value(false))
        .andExpect(jsonPath("$.content[0].createdAt").exists());
  }

  @Test
  @DisplayName("unread=true: прочитанные не возвращаются")
  void list_unreadFilter() throws Exception {
    // arrange
    Notification read = save(student, "read");
    save(student, "unread");
    read.markRead();
    notificationRepository.save(read);

    // act + assert
    mockMvc
        .perform(get("/api/users/me/notifications").param("unread", "true").with(asUser(student)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(1))
        .andExpect(jsonPath("$.content[0].message").value("unread"));
    mockMvc
        .perform(get("/api/users/me/notifications").with(asUser(student)))
        .andExpect(jsonPath("$.totalElements").value(2));
  }

  @Test
  @DisplayName("список без токена: 401")
  void list_noToken_returns401() throws Exception {
    mockMvc.perform(get("/api/users/me/notifications")).andExpect(status().isUnauthorized());
  }

  @Test
  @DisplayName("прочитано: 200 и read=true, повтор тоже 200")
  void markRead_returns200_andIdempotent() throws Exception {
    // arrange
    Long id = save(student, "hello").getId();

    // act + assert
    for (int attempt = 0; attempt < 2; attempt++) {
      mockMvc
          .perform(
              patch("/api/notifications/{id}", id)
                  .with(asUser(student))
                  .contentType("application/json")
                  .content("{\"read\":true}"))
          .andExpect(status().isOk())
          .andExpect(jsonPath("$.id").value(id))
          .andExpect(jsonPath("$.read").value(true));
    }
    mockMvc
        .perform(
            patch("/api/notifications/{id}", id)
                .with(asUser(student))
                .contentType("application/json")
                .content("{\"read\":false}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  @DisplayName("чужое и несуществующее уведомление: 404 NOTIFICATION_NOT_FOUND, чужое не меняется")
  void markRead_foreign_returns404() throws Exception {
    // arrange
    Long foreignId = save(teacher, "foreign").getId();

    // act + assert
    mockMvc
        .perform(
            patch("/api/notifications/{id}", foreignId)
                .with(asUser(student))
                .contentType("application/json")
                .content("{\"read\":true}"))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("NOTIFICATION_NOT_FOUND"));
    mockMvc
        .perform(
            patch("/api/notifications/{id}", 9999)
                .with(asUser(student))
                .contentType("application/json")
                .content("{\"read\":true}"))
        .andExpect(status().isNotFound());
    org.assertj.core.api.Assertions.assertThat(
            notificationRepository.findById(foreignId).orElseThrow().isRead())
        .isFalse();
  }
}
