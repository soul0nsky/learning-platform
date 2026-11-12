package ru.mifi.learning.dto;

import java.util.List;
import ru.mifi.learning.entity.QuestionType;

public record QuestionView(
    Long id,
    String text,
    QuestionType type,
    int points,
    int position,
    List<AnswerOptionView> options) {}
