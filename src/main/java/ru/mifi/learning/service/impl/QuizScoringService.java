package ru.mifi.learning.service.impl;

import java.util.Collection;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.mifi.learning.entity.QuestionType;

/**
 * Подсчёт баллов за тест. Класс чистый: ни репозиториев, ни сущностей, только значения на входе и
 * на выходе, поэтому проверяется обычным unit-тестом.
 */
@Component
public class QuizScoringService {

  /** Вопрос в виде, нужном для подсчёта: идентификаторы верных вариантов вместо сущностей. */
  public record ScoredQuestion(Long id, QuestionType type, int points, Set<Long> correctIds) {}

  /** Набранные и максимальные баллы и процент, округлённый вниз. */
  public record Score(int score, int maxScore, int percent) {}

  /**
   * Вопрос засчитывается целиком или не засчитывается. {@code SINGLE_CHOICE}: выбран ровно один
   * вариант и он верный. {@code MULTIPLE_CHOICE}: множество выбранных совпадает с множеством верных
   * (лишний или пропущенный вариант дают 0). Нет ответа на вопрос: 0 баллов.
   *
   * <p>Процент: {@code score * 100 / maxScore} с округлением вниз, 66.6 % считается как 66 %, чтобы
   * порог «не меньше 67 %» не засчитывался по округлению вверх. Если вопросов нет, процент 0.
   *
   * @param answers идентификатор вопроса и выбранные варианты; отсутствующий ключ и {@code null}
   *     значение означают «не отвечал»
   */
  public Score score(Collection<ScoredQuestion> questions, Map<Long, Set<Long>> answers) {
    int earned = 0;
    int max = 0;
    for (ScoredQuestion question : questions) {
      max += question.points();
      if (isCorrect(question, answers.get(question.id()))) {
        earned += question.points();
      }
    }
    int percent = max == 0 ? 0 : (int) (earned * 100L / max);
    return new Score(earned, max, percent);
  }

  private boolean isCorrect(ScoredQuestion question, Set<Long> selected) {
    if (selected == null || selected.isEmpty()) {
      return false;
    }
    if (question.type() == QuestionType.SINGLE_CHOICE) {
      return selected.size() == 1 && question.correctIds().contains(selected.iterator().next());
    }
    return selected.equals(question.correctIds());
  }
}
