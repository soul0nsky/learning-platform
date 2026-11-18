package ru.mifi.learning.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.CourseReview;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.CourseReviewRepository;

class ReviewControllerIT extends CourseContentIntegrationTest {

  private static final String REVIEW = "{\"rating\":5,\"comment\":\"Отличный курс\"}";

  @Autowired CourseReviewRepository reviewRepository;

  private Course course;
  private User outsider;

  @BeforeEach
  void setUpCourse() {
    course = courseWithLesson(teacher);
    enroll(student, course);
    outsider = saveUser(Role.STUDENT);
  }

  private CourseReview saveReview(User author, int rating) {
    return reviewRepository.save(new CourseReview(course, author, rating, "комментарий"));
  }

  @Test
  @DisplayName("отзыв записанного студента: 201, Location на отзыв, автор в ответе")
  void create_enrolledStudent_returns201() throws Exception {
    // act
    MvcResult result =
        mockMvc
            .perform(
                withJson(
                    post("/api/courses/{id}/reviews", course.getId()), asUser(student), REVIEW))
            .andExpect(status().isCreated())
            .andDo(locationOpens(asUser(student)))
            .andExpect(jsonPath("$.courseId").value(course.getId()))
            .andExpect(jsonPath("$.rating").value(5))
            .andExpect(jsonPath("$.comment").value("Отличный курс"))
            .andExpect(jsonPath("$.author.id").value(student.getId()))
            .andExpect(jsonPath("$.author.name").value(student.getName()))
            .andReturn();

    // assert
    long id = idOf(result);
    assertThat(result.getResponse().getHeader("Location")).isEqualTo("/api/reviews/" + id);
    assertThat(reviewRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("второй отзыв того же студента о курсе: 409 ALREADY_REVIEWED, отзыв один")
  void create_twice_returns409AlreadyReviewed() throws Exception {
    mockMvc
        .perform(
            withJson(post("/api/courses/{id}/reviews", course.getId()), asUser(student), REVIEW))
        .andExpect(status().isCreated());

    mockMvc
        .perform(
            withJson(post("/api/courses/{id}/reviews", course.getId()), asUser(student), REVIEW))
        .andExpect(status().isConflict())
        .andExpect(jsonPath("$.error").value("ALREADY_REVIEWED"));
    assertThat(reviewRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("студент не записан на курс: 403 NOT_ENROLLED, отзыва нет")
  void create_notEnrolled_returns403() throws Exception {
    mockMvc
        .perform(
            withJson(post("/api/courses/{id}/reviews", course.getId()), asUser(outsider), REVIEW))
        .andExpect(status().isForbidden())
        .andExpect(jsonPath("$.error").value("NOT_ENROLLED"));
    assertThat(reviewRepository.count()).isZero();
  }

  @Test
  @DisplayName("создание отзыва: преподаватель 403, аноним 401, курса нет 404")
  void create_wrongRoleAnonymousOrUnknownCourse_returnsErrors() throws Exception {
    mockMvc
        .perform(
            withJson(post("/api/courses/{id}/reviews", course.getId()), asUser(teacher), REVIEW))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(
            post("/api/courses/{id}/reviews", course.getId())
                .contentType("application/json")
                .content(REVIEW))
        .andExpect(status().isUnauthorized());
    mockMvc
        .perform(withJson(post("/api/courses/{id}/reviews", 9999), asUser(student), REVIEW))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"));
  }

  @Test
  @DisplayName("оценка вне 1..5 и длинный комментарий: 400 с fieldErrors")
  void create_ratingOutOfRange_returns400() throws Exception {
    mockMvc
        .perform(
            withJson(
                post("/api/courses/{id}/reviews", course.getId()),
                asUser(student),
                "{\"rating\":6}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("rating")));
    mockMvc
        .perform(
            withJson(
                post("/api/courses/{id}/reviews", course.getId()),
                asUser(student),
                "{\"rating\":0}"))
        .andExpect(status().isBadRequest());
    mockMvc
        .perform(
            withJson(
                post("/api/courses/{id}/reviews", course.getId()),
                asUser(student),
                "{\"rating\":3,\"comment\":\"" + "x".repeat(2001) + "\"}"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.fieldErrors[*].field").value(hasItem("comment")));
    assertThat(reviewRepository.count()).isZero();
  }

  @Test
  @DisplayName("список отзывов открыт без токена: новые сверху, у каждого автор")
  void list_newestFirst_withAuthor() throws Exception {
    // arrange
    User second = enrolledOf(course);
    saveReview(student, 3);
    saveReview(second, 5);

    // act + assert
    mockMvc
        .perform(get("/api/courses/{id}/reviews", course.getId()))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.totalElements").value(2))
        .andExpect(jsonPath("$.content[0].author.id").value(second.getId()))
        .andExpect(jsonPath("$.content[0].author.name").value(second.getName()))
        .andExpect(jsonPath("$.content[0].rating").value(5))
        .andExpect(jsonPath("$.content[1].author.id").value(student.getId()))
        .andExpect(jsonPath("$.content[1].rating").value(3));
    mockMvc
        .perform(get("/api/courses/{id}/reviews", 9999))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("COURSE_NOT_FOUND"));
  }

  @Test
  @DisplayName("удаление своего отзыва: 204, отзыв исчез")
  void delete_own_returns204() throws Exception {
    CourseReview review = saveReview(student, 4);

    mockMvc
        .perform(delete("/api/reviews/{id}", review.getId()).with(asUser(student)))
        .andExpect(status().isNoContent());
    assertThat(reviewRepository.count()).isZero();
    mockMvc
        .perform(delete("/api/reviews/{id}", review.getId()).with(asUser(student)))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.error").value("REVIEW_NOT_FOUND"));
  }

  @Test
  @DisplayName("удаление чужого отзыва студентом: 403, отзыв на месте")
  void delete_foreign_returns403() throws Exception {
    CourseReview review = saveReview(student, 4);
    User other = enrolledOf(course);

    mockMvc
        .perform(delete("/api/reviews/{id}", review.getId()).with(asUser(other)))
        .andExpect(status().isForbidden());
    mockMvc
        .perform(delete("/api/reviews/{id}", review.getId()))
        .andExpect(status().isUnauthorized());
    assertThat(reviewRepository.count()).isEqualTo(1);
  }

  @Test
  @DisplayName("удаление чужого отзыва администратором: 204")
  void delete_byAdmin_returns204() throws Exception {
    CourseReview review = saveReview(student, 4);

    mockMvc
        .perform(delete("/api/reviews/{id}", review.getId()).with(asUser(admin)))
        .andExpect(status().isNoContent());
    assertThat(reviewRepository.count()).isZero();
  }

  private User enrolledOf(Course target) {
    User user = saveUser(Role.STUDENT);
    enroll(user, target);
    return user;
  }
}
