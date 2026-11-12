package ru.mifi.learning.dto;

public record ProfileResponse(Long userId, String bio, String avatarUrl, ContactInfoDto contacts) {}
