package ru.mifi.learning.dto;

import java.time.LocalDate;
import java.util.List;

public record CourseDetails(
    Long id,
    String title,
    String description,
    CategoryResponse category,
    UserRef teacher,
    Integer durationWeeks,
    LocalDate startDate,
    List<TagResponse> tags,
    List<ModuleDetails> modules,
    Long version) {}
