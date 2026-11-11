package ru.mifi.learning.repository;

import java.util.List;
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
}
