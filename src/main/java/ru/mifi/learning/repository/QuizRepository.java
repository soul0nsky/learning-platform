package ru.mifi.learning.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.mifi.learning.entity.Quiz;

public interface QuizRepository extends JpaRepository<Quiz, Long> {

  /**
   * Тест с вопросами; варианты читаются отдельно ({@link QuestionRepository}): две коллекции-списка
   * в одном запросе дают {@code MultipleBagFetchException}.
   */
  @EntityGraph(attributePaths = {"questions"})
  Optional<Quiz> findWithQuestionsById(Long id);
}
