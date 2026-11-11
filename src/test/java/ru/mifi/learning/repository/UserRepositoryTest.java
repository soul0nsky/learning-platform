package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.exception.ConstraintErrorCodes;
import ru.mifi.learning.support.PostgresContainer;
import ru.mifi.learning.support.TestData;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class UserRepositoryTest implements PostgresContainer {

  @Autowired UserRepository userRepository;

  @Test
  @DisplayName("e-mail хранится в нижнем регистре и ищется по нему")
  void save_mixedCaseEmail_storedLowerCase() {
    // arrange
    User user = TestData.user("Student@Example.COM");

    // act
    userRepository.saveAndFlush(user);

    // assert
    assertThat(userRepository.findByEmail("student@example.com")).isPresent();
    assertThat(userRepository.existsByEmail("student@example.com")).isTrue();
  }

  @Test
  @DisplayName(
      "второй пользователь с тем же e-mail даёт нарушение uk_users_email и код EMAIL_TAKEN")
  void save_duplicateEmail_throwsAndMapsToEmailTaken() {
    // arrange
    userRepository.saveAndFlush(TestData.user("same@example.com"));

    // act + assert
    assertThatThrownBy(() -> userRepository.saveAndFlush(TestData.user("same@example.com")))
        .isInstanceOf(DataIntegrityViolationException.class)
        .satisfies(ex -> assertThat(ConstraintErrorCodes.codeFor(ex)).isEqualTo("EMAIL_TAKEN"));
  }

  @Test
  @DisplayName("пользователь сохраняется с ролью строкой и временными метками")
  void save_user_setsAuditTimestamps() {
    // act
    User saved = userRepository.saveAndFlush(TestData.user(Role.ADMIN));

    // assert
    assertThat(saved.getId()).isNotNull();
    assertThat(saved.getCreatedAt()).isNotNull();
    assertThat(saved.getUpdatedAt()).isNotNull();
    assertThat(userRepository.findById(saved.getId()).orElseThrow().getRole())
        .isEqualTo(Role.ADMIN);
  }
}
