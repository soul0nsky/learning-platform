package ru.mifi.learning.dto;

import java.time.Instant;
import ru.mifi.learning.entity.Role;

public record UserResponse(Long id, String name, String email, Role role, Instant createdAt) {}
