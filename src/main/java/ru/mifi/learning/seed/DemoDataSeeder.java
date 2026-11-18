package ru.mifi.learning.seed;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.StringUtils;
import ru.mifi.learning.repository.UserRepository;

/**
 * Предзаполняет пустую базу демо-данными через сервисы: те же бизнес-проверки и события, что у API
 * (Bean Validation и {@code @PreAuthorize} стоят на контроллерах и здесь не участвуют). Если в базе
 * есть хотя бы один пользователь, сидер ничего не делает.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

  private final UserRepository userRepository;
  private final DemoUsers users;
  private final DemoCatalog catalog;
  private final DemoLearning learning;
  private final TransactionTemplate transaction;
  private final String password;

  public DemoDataSeeder(
      UserRepository userRepository,
      DemoUsers users,
      DemoCatalog catalog,
      DemoLearning learning,
      PlatformTransactionManager transactionManager,
      @Value("${app.seed.password:}") String password) {
    this.userRepository = userRepository;
    this.users = users;
    this.catalog = catalog;
    this.learning = learning;
    this.transaction = new TransactionTemplate(transactionManager);
    this.password = password;
  }

  @Override
  public void run(ApplicationArguments args) {
    if (userRepository.count() > 0) {
      log.info("в базе уже есть пользователи, сидер пропущен");
      return;
    }
    if (!StringUtils.hasText(password)) {
      log.warn("app.seed.password не задан: демо-данные не созданы");
      return;
    }
    // Одна транзакция: сбой на любом шаге оставляет базу пустой, и следующий старт начнёт заново.
    transaction.executeWithoutResult(status -> seed());
    log.info("демо-данные созданы");
  }

  private void seed() {
    DemoAccounts accounts = users.create(password);
    DemoCourses courses = catalog.create(accounts);
    learning.create(accounts, courses);
  }
}
