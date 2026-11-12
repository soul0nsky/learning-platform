package ru.mifi.learning.service.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import ru.mifi.learning.entity.QuestionType;
import ru.mifi.learning.service.impl.QuizScoringService.Score;
import ru.mifi.learning.service.impl.QuizScoringService.ScoredQuestion;

/** Чистый unit-тест: без Spring и без базы. */
class QuizScoringServiceTest {

  private final QuizScoringService scoring = new QuizScoringService();

  private static ScoredQuestion single(long id, int points, long correct) {
    return new ScoredQuestion(id, QuestionType.SINGLE_CHOICE, points, Set.of(correct));
  }

  private static ScoredQuestion multiple(long id, int points, long... correct) {
    Set<Long> correctIds = new java.util.HashSet<>();
    for (long optionId : correct) {
      correctIds.add(optionId);
    }
    return new ScoredQuestion(id, QuestionType.MULTIPLE_CHOICE, points, correctIds);
  }

  @Test
  @DisplayName("все ответы верные: максимум баллов и 100 %")
  void score_allCorrect_returnsFullScore() {
    // arrange
    List<ScoredQuestion> questions = List.of(single(1, 1, 11), multiple(2, 1, 21, 22));
    Map<Long, Set<Long>> answers = Map.of(1L, Set.of(11L), 2L, Set.of(21L, 22L));

    // act
    Score score = scoring.score(questions, answers);

    // assert
    assertThat(score).isEqualTo(new Score(2, 2, 100));
  }

  @Test
  @DisplayName("верен только один из двух вопросов: половина баллов")
  void score_partiallyCorrect_returnsPartialScore() {
    // arrange
    List<ScoredQuestion> questions = List.of(single(1, 1, 11), single(2, 1, 21));
    Map<Long, Set<Long>> answers = Map.of(1L, Set.of(11L), 2L, Set.of(99L));

    // act
    Score score = scoring.score(questions, answers);

    // assert
    assertThat(score).isEqualTo(new Score(1, 2, 50));
  }

  @Test
  @DisplayName("MULTIPLE: лишний выбранный вариант обнуляет вопрос")
  void score_multipleWithExtraOption_givesZero() {
    // arrange
    List<ScoredQuestion> questions = List.of(multiple(1, 3, 11, 12));

    // act
    Score score = scoring.score(questions, Map.of(1L, Set.of(11L, 12L, 13L)));

    // assert
    assertThat(score).isEqualTo(new Score(0, 3, 0));
  }

  @Test
  @DisplayName("MULTIPLE: не все верные выбраны, вопрос не засчитывается")
  void score_multipleWithMissingOption_givesZero() {
    // arrange
    List<ScoredQuestion> questions = List.of(multiple(1, 2, 11, 12));

    // act
    Score score = scoring.score(questions, Map.of(1L, Set.of(11L)));

    // assert
    assertThat(score.score()).isZero();
  }

  @Test
  @DisplayName("нет ответов вообще, пустое множество и null: 0 баллов, максимум считается")
  void score_noAnswers_givesZero() {
    // arrange
    List<ScoredQuestion> questions =
        List.of(single(1, 1, 11), single(2, 1, 21), multiple(3, 2, 31));
    Map<Long, Set<Long>> answers = new java.util.HashMap<>();
    answers.put(2L, Set.of());
    answers.put(3L, null);

    // act
    Score empty = scoring.score(questions, Map.of());
    Score blanks = scoring.score(questions, answers);

    // assert
    assertThat(empty).isEqualTo(new Score(0, 4, 0));
    assertThat(blanks).isEqualTo(new Score(0, 4, 0));
  }

  @Test
  @DisplayName("SINGLE: два выбранных варианта не засчитываются, даже если верный среди них")
  void score_singleWithTwoSelected_givesZero() {
    // arrange
    List<ScoredQuestion> questions = List.of(single(1, 1, 11));

    // act
    Score score = scoring.score(questions, Map.of(1L, Set.of(11L, 12L)));

    // assert
    assertThat(score.score()).isZero();
  }

  @Test
  @DisplayName("баллы разного веса: процент считается от суммы баллов, а не от числа вопросов")
  void score_questionsWithDifferentPoints_weightsByPoints() {
    // arrange
    List<ScoredQuestion> questions = List.of(single(1, 1, 11), single(2, 3, 21));

    // act
    Score onlyHeavy = scoring.score(questions, Map.of(2L, Set.of(21L)));
    Score onlyLight = scoring.score(questions, Map.of(1L, Set.of(11L)));

    // assert
    assertThat(onlyHeavy).isEqualTo(new Score(3, 4, 75));
    assertThat(onlyLight).isEqualTo(new Score(1, 4, 25));
  }

  @Test
  @DisplayName("процент округляется вниз: 2 из 3 даёт 66, а не 67")
  void score_fraction_roundsPercentDown() {
    // arrange
    List<ScoredQuestion> questions = List.of(single(1, 1, 11), single(2, 1, 21), single(3, 1, 31));

    // act
    Score score = scoring.score(questions, Map.of(1L, Set.of(11L), 2L, Set.of(21L)));

    // assert
    assertThat(score).isEqualTo(new Score(2, 3, 66));
  }

  @Test
  @DisplayName("ответ на вопрос, которого нет в тесте, баллов не даёт")
  void score_answerForUnknownQuestion_isIgnored() {
    // arrange
    List<ScoredQuestion> questions = List.of(single(1, 1, 11));

    // act
    Score score = scoring.score(questions, Map.of(1L, Set.of(11L), 777L, Set.of(1L)));

    // assert
    assertThat(score).isEqualTo(new Score(1, 1, 100));
  }

  @Test
  @DisplayName("тест без вопросов: 0 из 0 и 0 %, деления на ноль нет")
  void score_noQuestions_returnsZeroPercent() {
    // act
    Score score = scoring.score(List.of(), Map.of());

    // assert
    assertThat(score).isEqualTo(new Score(0, 0, 0));
  }
}
