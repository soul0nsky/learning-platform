package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.ContactInfo;
import ru.mifi.learning.entity.Notification;
import ru.mifi.learning.entity.NotificationType;
import ru.mifi.learning.entity.Profile;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.PostgresContainer;
import ru.mifi.learning.support.TestData;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class ProfileRepositoryTest implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired EntityManagerFactory entityManagerFactory;
  @Autowired UserRepository userRepository;
  @Autowired ProfileRepository profileRepository;
  @Autowired NotificationRepository notificationRepository;

  private Statistics statistics() {
    return entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
  }

  @Test
  @DisplayName("id профиля равен id пользователя, контакты и поля сохраняются")
  void save_profile_idEqualsUserId() {
    // arrange
    User user = entityManager.persistAndFlush(TestData.user(Role.STUDENT));
    Profile profile = new Profile(user);
    profile.setBio("bio");
    profile.setAvatarUrl("https://example.com/a.png");
    profile.setContacts(new ContactInfo("+70000000000", "@tg", "Moscow"));

    // act
    profileRepository.saveAndFlush(profile);
    entityManager.clear();
    Profile found = profileRepository.findById(user.getId()).orElseThrow();

    // assert
    assertThat(found.getId()).isEqualTo(user.getId());
    assertThat(found.getBio()).isEqualTo("bio");
    assertThat(found.getContacts().getCity()).isEqualTo("Moscow");
  }

  @Test
  @DisplayName("загрузка User по id выполняет ровно один SQL-запрос: обратной связи на профиль нет")
  void findUserById_inTransaction_executesSingleQuery() {
    // arrange
    User user = entityManager.persistAndFlush(TestData.user(Role.STUDENT));
    entityManager.persistAndFlush(new Profile(user));
    entityManager.clear();
    statistics().clear();

    // act
    userRepository.findById(user.getId()).orElseThrow();
    long statements = statistics().getPrepareStatementCount();

    // assert
    assertThat(statements).isEqualTo(1);
  }

  @Test
  @DisplayName("удаление пользователя убирает профиль и уведомления на стороне БД")
  void deleteUser_cascadesProfileAndNotificationsInDatabase() {
    // arrange
    User user = entityManager.persistAndFlush(TestData.user(Role.STUDENT));
    entityManager.persistAndFlush(new Profile(user));
    entityManager.persistAndFlush(
        new Notification(user, NotificationType.ENROLLED, "Вы записаны на курс"));
    entityManager.clear();

    // act
    userRepository.deleteById(user.getId());
    userRepository.flush();
    entityManager.clear();

    // assert
    assertThat(profileRepository.findById(user.getId())).isEmpty();
    assertThat(notificationRepository.count()).isZero();
  }
}
