package ru.mifi.learning.dto;

import java.util.List;

/** Успеваемость студента по всем его курсам. */
public record StudentPerformance(Long studentId, List<CoursePerformance> courses) {}
