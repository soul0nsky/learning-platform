package ru.mifi.learning.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.URL;

/** PUT: профиль заменяется целиком, отсутствующие поля становятся пустыми. */
public record ProfileRequest(
    @Size(max = 2000) String bio,
    @URL @Size(max = 500) String avatarUrl,
    @Valid ContactInfoDto contacts) {}
