package ru.mifi.learning.seed;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.mifi.learning.dto.AnswerOptionRequest;
import ru.mifi.learning.dto.QuestionRequest;
import ru.mifi.learning.dto.QuestionResponse;
import ru.mifi.learning.dto.QuizRequest;
import ru.mifi.learning.entity.QuestionType;
import ru.mifi.learning.service.QuestionService;
import ru.mifi.learning.service.QuizService;

/** Тесты модулей курса: параметры теста и три вопроса (одиночный и множественный выбор). */
@Component
@RequiredArgsConstructor
class DemoQuizzes {

  /** Вопрос в виде данных: индексы верных вариантов считаются по порядку {@code options}. */
  private record Spec(String text, QuestionType type, List<String> options, Set<Integer> correct) {}

  private static final List<Spec> ENTITIES_QUIZ =
      List.of(
          new Spec(
              "Какая аннотация объявляет класс сущностью JPA?",
              QuestionType.SINGLE_CHOICE,
              List.of("@Entity", "@Component", "@Service", "@Bean"),
              Set.of(0)),
          new Spec(
              "Какие стратегии генерации ключа есть у @GeneratedValue?",
              QuestionType.MULTIPLE_CHOICE,
              List.of("IDENTITY", "SEQUENCE", "FETCH", "CASCADE"),
              Set.of(0, 1)),
          new Spec(
              "Какой тип загрузки связи в Hibernate откладывает запрос до обращения?",
              QuestionType.SINGLE_CHOICE,
              List.of("EAGER", "LAZY", "STATIC", "BATCH"),
              Set.of(1)));

  private static final List<Spec> RELATIONS_QUIZ =
      List.of(
          new Spec(
              "Какая сторона двусторонней связи хранит внешний ключ?",
              QuestionType.SINGLE_CHOICE,
              List.of("Владеющая", "Обратная", "Любая", "Ни одна"),
              Set.of(0)),
          new Spec(
              "Как избежать проблемы N+1?",
              QuestionType.MULTIPLE_CHOICE,
              List.of("JOIN FETCH", "EntityGraph", "Удалить индексы", "Увеличить пул соединений"),
              Set.of(0, 1)),
          new Spec(
              "Что задаёт атрибут mappedBy?",
              QuestionType.SINGLE_CHOICE,
              List.of("Имя таблицы", "Поле владеющей стороны", "Тип каскада", "Стратегию ключа"),
              Set.of(1)));

  /** Созданный тест: идентификатор и вопросы с идентификаторами вариантов. */
  record DemoQuiz(Long id, List<QuestionResponse> questions) {}

  private final QuizService quizService;
  private final QuestionService questionService;

  /** Тест первого модуля; вопросы приходят с идентификаторами вариантов для шага обучения. */
  DemoQuiz addEntitiesQuiz(Long moduleId) {
    return addQuiz(moduleId, "Тест: сущности и ключи", ENTITIES_QUIZ);
  }

  DemoQuiz addRelationsQuiz(Long moduleId) {
    return addQuiz(moduleId, "Тест: связи и выборки", RELATIONS_QUIZ);
  }

  private DemoQuiz addQuiz(Long moduleId, String title, List<Spec> specs) {
    Long quizId = quizService.saveQuiz(moduleId, new QuizRequest(title, 20, 60, null)).quiz().id();
    List<QuestionResponse> questions = new ArrayList<>();
    for (Spec spec : specs) {
      questions.add(questionService.addQuestion(quizId, toRequest(spec)));
    }
    return new DemoQuiz(quizId, questions);
  }

  private QuestionRequest toRequest(Spec spec) {
    List<AnswerOptionRequest> options =
        IntStream.range(0, spec.options().size())
            .mapToObj(
                i -> new AnswerOptionRequest(spec.options().get(i), spec.correct().contains(i), i))
            .toList();
    return new QuestionRequest(spec.text(), spec.type(), 1, null, options);
  }
}
