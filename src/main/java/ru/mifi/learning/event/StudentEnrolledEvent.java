package ru.mifi.learning.event;

/** Студент записан на курс. */
public record StudentEnrolledEvent(
    Long enrollmentId, Long studentId, Long courseId, String courseTitle) {}
