package ru.mifi.learning.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ru.mifi.learning.dto.validation.MaxUtf8Bytes;
import ru.mifi.learning.entity.Role;

/** Частичное обновление: переданные поля меняются, {@code null} означает «не менять». */
public record UpdateUserRequest(
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") @Size(max = 100) String name,
    @Pattern(regexp = ".*\\S.*", message = "не должно быть пустым") @Email @Size(max = 255)
        String email,
    @Size(min = 8, max = 72) @MaxUtf8Bytes(72) String password,
    Role role) {}
