package ru.mifi.learning;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;
import ru.mifi.learning.support.PostgresContainer;

@SpringBootTest
@ActiveProfiles("test")
class ApplicationContextIT implements PostgresContainer {

  @Autowired DataSource dataSource;
  @Autowired Environment environment;

  @Test
  @DisplayName("контекст поднимается в профиле test на контейнере PostgreSQL")
  void contextLoads_testProfile_usesContainerDatabase() throws Exception {
    // arrange
    String containerUrl = POSTGRES.getJdbcUrl();

    // act
    String actualUrl = dataSource.getConnection().getMetaData().getURL();

    // assert
    assertThat(actualUrl).isEqualTo(containerUrl);
    assertThat(environment.getActiveProfiles()).containsExactly("test");
  }
}
