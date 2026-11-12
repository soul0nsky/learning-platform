package ru.mifi.learning.service.impl;

import java.util.List;
import ru.mifi.learning.dto.AnswerOptionRequest;
import ru.mifi.learning.entity.AnswerOption;
import ru.mifi.learning.entity.Question;
import ru.mifi.learning.entity.QuestionType;
import ru.mifi.learning.exception.BusinessRuleException;

/** Сборка вопроса с вариантами из запроса и проверка вариантов. */
final class QuestionAssembler {

  private QuestionAssembler() {}

  /** Хотя бы один верный вариант; у одиночного выбора ровно один. */
  static void requireValidShape(QuestionType type, long correctCount) {
    if (correctCount < 1) {
      throw new BusinessRuleException(
          "INVALID_QUESTION", "У вопроса должен быть хотя бы один верный вариант");
    }
    if (type == QuestionType.SINGLE_CHOICE && correctCount != 1) {
      throw new BusinessRuleException(
          "INVALID_QUESTION", "У вопроса с одним ответом верным должен быть ровно один вариант");
    }
  }

  static long countCorrect(List<AnswerOptionRequest> options) {
    return options.stream().filter(AnswerOptionRequest::correct).count();
  }

  /** Варианты без {@code position} получают номер по порядку передачи. */
  static void fillOptions(Question question, List<AnswerOptionRequest> options) {
    for (int index = 0; index < options.size(); index++) {
      AnswerOptionRequest option = options.get(index);
      int position = option.position() != null ? option.position() : index;
      question.addOption(new AnswerOption(option.text().trim(), option.correct(), position));
    }
  }
}
