package ru.mifi.learning.dto;

import java.time.LocalDate;
import java.util.List;

public record CourseSummary(
    Long id,
    String title,
    CategoryResponse category,
    UserRef teacher,
    Integer durationWeeks,
    LocalDate startDate,
    List<TagResponse> tags) {}
