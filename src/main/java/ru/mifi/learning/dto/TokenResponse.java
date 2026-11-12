package ru.mifi.learning.dto;

/**
 * @param expiresIn срок жизни токена в секундах
 */
public record TokenResponse(String accessToken, String tokenType, long expiresIn) {}
