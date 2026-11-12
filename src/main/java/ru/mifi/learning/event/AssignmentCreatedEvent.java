package ru.mifi.learning.event;

/** Преподаватель добавил задание к уроку. */
public record AssignmentCreatedEvent(Long assignmentId, Long courseId) {}
