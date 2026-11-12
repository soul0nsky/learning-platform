package ru.mifi.learning.event;

/** Студент набрал проходной балл в тесте. */
public record QuizPassedEvent(Long submissionId, Long studentId, Long quizId) {}
