package ru.mifi.learning.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SubmissionRequest(@NotBlank @Size(max = 100000) String content) {}
