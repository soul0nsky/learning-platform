package ru.mifi.learning.support;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Один контейнер PostgreSQL на JVM для всех интеграционных тестов, общий для {@code @DataJpaTest} и
 * {@code @SpringBootTest}. {@code @Testcontainers} на тестах не ставить: расширение остановит
 * контейнер после первого класса.
 */
public interface PostgresContainer {

  @ServiceConnection PostgreSQLContainer<?> POSTGRES = Holder.start();

  /** Вынесено в класс, чтобы запуск не зависел от порядка инициализации интерфейса. */
  final class Holder {
    private Holder() {}

    static PostgreSQLContainer<?> start() {
      PostgreSQLContainer<?> container = new PostgreSQLContainer<>("postgres:17-alpine");
      container.start();
      return container;
    }
  }
}
