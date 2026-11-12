package ru.mifi.learning.repository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Question;

public interface QuestionRepository extends JpaRepository<Question, Long> {

  /**
   * Вопросы теста вместе с вариантами: коллекция одна, поэтому без {@code
   * MultipleBagFetchException}.
   */
  @EntityGraph(attributePaths = {"options"})
  List<Question> findByQuizIdOrderByPositionAscIdAsc(Long quizId);

  /**
   * Вопрос с тестом (для проверки прав и блокировки) и вариантами: тест это to-one связь, коллекция
   * вариантов одна.
   */
  @EntityGraph(attributePaths = {"quiz", "options"})
  Optional<Question> findWithQuizAndOptionsById(Long id);
}
