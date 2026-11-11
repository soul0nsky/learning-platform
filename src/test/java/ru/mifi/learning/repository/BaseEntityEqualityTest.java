package ru.mifi.learning.repository;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.hibernate.proxy.HibernateProxy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase.Replace;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.entity.Role;
import ru.mifi.learning.entity.User;
import ru.mifi.learning.support.PostgresContainer;
import ru.mifi.learning.support.TestData;

@DataJpaTest
@AutoConfigureTestDatabase(replace = Replace.NONE)
@ActiveProfiles("test")
class BaseEntityEqualityTest implements PostgresContainer {

  @Autowired TestEntityManager entityManager;
  @Autowired UserRepository userRepository;

  @Test
  @DisplayName("прокси и загруженная сущность с одним id равны и дают одну запись в HashSet")
  void equals_proxyAndLoadedEntity_equalAndSingleSetElement() {
    // arrange
    Long id = entityManager.persistAndFlush(TestData.user(Role.STUDENT)).getId();
    entityManager.clear();
    User loaded = userRepository.findById(id).orElseThrow();
    entityManager.clear();
    User proxy = userRepository.getReferenceById(id);

    // act
    Set<User> set = new HashSet<>();
    set.add(loaded);
    set.add(proxy);

    // assert
    assertThat(proxy).isInstanceOf(HibernateProxy.class).isNotSameAs(loaded);
    assertThat(loaded.equals(proxy)).isTrue();
    assertThat(proxy.equals(loaded)).isTrue();
    assertThat(set).hasSize(1);
  }

  @Test
  @DisplayName(
      "неинициализированный отсоединённый прокси сравнивается без LazyInitializationException")
  void equals_detachedUninitializedProxy_comparesByIdWithoutInitialization() {
    // arrange
    Long id = entityManager.persistAndFlush(TestData.user(Role.TEACHER)).getId();
    entityManager.clear();
    User loaded = userRepository.findById(id).orElseThrow();
    entityManager.clear();
    User proxy = userRepository.getReferenceById(id);
    entityManager.detach(proxy);

    // act + assert
    assertThat(loaded.equals(proxy)).isTrue();
    assertThat(new HashSet<>(Set.of(loaded)).contains(proxy)).isTrue();
  }

  @Test
  @DisplayName("две новые сущности без id не равны друг другу, но равны сами себе")
  void equals_twoTransientEntities_notEqual() {
    // arrange
    User first = TestData.user(Role.STUDENT);
    User second = TestData.user(Role.STUDENT);

    // act + assert
    assertThat(first.getId()).isNull();
    assertThat(first).isNotEqualTo(second);
    assertThat(first).isEqualTo(first);
    assertThat(new HashSet<>(Set.of(first, second))).hasSize(2);
  }

  @Test
  @DisplayName("сущности разных классов с одним id не равны")
  void equals_differentClassesSameId_notEqual() {
    // arrange
    User user = entityManager.persistAndFlush(TestData.user(Role.STUDENT));
    var category = entityManager.persistAndFlush(TestData.category());

    // act + assert
    assertThat(user.getId()).isNotNull();
    assertThat(user.equals(category)).isFalse();
  }
}
