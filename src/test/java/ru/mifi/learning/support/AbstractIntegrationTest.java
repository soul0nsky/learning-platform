package ru.mifi.learning.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultHandler;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import ru.mifi.learning.entity.Category;
import ru.mifi.learning.entity.Course;
import ru.mifi.learning.entity.Profile;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.repository.CategoryRepository;
import ru.mifi.learning.repository.CourseRepository;
import ru.mifi.learning.repository.ProfileRepository;
import ru.mifi.learning.repository.UserRepository;

/**
 * Общая основа сквозных тестов: контейнер PostgreSQL, MockMvc, очистка таблиц после каждого теста
 * (web-тест коммитит данные, откат не поможет) и пара фабрик пользователей и токенов.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public abstract class AbstractIntegrationTest implements PostgresContainer {

  protected static final String PASSWORD = "password123";

  @Autowired protected MockMvc mockMvc;
  @Autowired protected UserRepository userRepository;
  @Autowired protected ProfileRepository profileRepository;
  @Autowired protected CategoryRepository categoryRepository;
  @Autowired protected CourseRepository courseRepository;
  @Autowired protected PasswordEncoder passwordEncoder;
  @Autowired protected JdbcTemplate jdbcTemplate;
  @Autowired protected PlatformTransactionManager transactionManager;

  @AfterEach
  void truncateAllTables() {
    List<String> tables =
        jdbcTemplate.queryForList(
            "select quote_ident(tablename) from pg_tables where schemaname = 'public'",
            String.class);
    if (!tables.isEmpty()) {
      jdbcTemplate.execute(
          "TRUNCATE TABLE " + String.join(", ", tables) + " RESTART IDENTITY CASCADE");
    }
  }

  /** Сохранённый пользователь с профилем и паролем {@link #PASSWORD}. */
  protected User saveUser(Role role) {
    User user = TestData.user(role);
    user.setPasswordHash(passwordEncoder.encode(PASSWORD));
    // Профиль с @MapsId нельзя привязать к отсоединённому пользователю: оба шага в одной
    // транзакции.
    return new TransactionTemplate(transactionManager)
        .execute(
            status -> {
              User saved = userRepository.save(user);
              profileRepository.save(new Profile(saved));
              return saved;
            });
  }

  protected Course saveCourse(User teacher) {
    Category category = categoryRepository.save(TestData.category());
    return courseRepository.save(TestData.courseWithStructure(category, teacher, 1, 1));
  }

  /** Токен как после проверки подписи: {@code sub} и роль заданы явно, конвертер не участвует. */
  /** Адрес из заголовка Location ответа 201 открывается GET'ом с теми же правами: 200. */
  protected ResultHandler locationOpens(RequestPostProcessor auth) {
    return result -> {
      String location = result.getResponse().getHeader("Location");
      assertThat(location).as("Location").isNotBlank();
      mockMvc
          .perform(
              org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                      java.net.URI.create(location).getPath())
                  .with(auth))
          .andExpect(
              org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk());
    };
  }

  protected static RequestPostProcessor asUser(User user) {
    return jwt()
        .jwt(token -> token.subject(String.valueOf(user.getId())))
        .authorities(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
  }
}
