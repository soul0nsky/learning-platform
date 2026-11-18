package ru.mifi.learning.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import ru.mifi.learning.dto.validation.MaxUtf8Bytes;
import ru.mifi.learning.entity.Role;

public record CreateUserRequest(
    @NotBlank @Size(max = 100) String name,
    @NotBlank @Email @Size(max = 255) String email,
    @NotBlank @Size(min = 8, max = 72) @MaxUtf8Bytes(72) String password,
    @NotNull Role role) {}
