package ru.mifi.learning.event;

/** Преподаватель оценил решение. */
public record SubmissionGradedEvent(Long submissionId, Long studentId) {}
