package ru.mifi.learning.dto;

import jakarta.validation.constraints.Size;

public record ContactInfoDto(
    @Size(max = 32) String phone, @Size(max = 64) String telegram, @Size(max = 100) String city) {}
