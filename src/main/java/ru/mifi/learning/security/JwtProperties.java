package ru.mifi.learning.security;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

/**
 * Настройки токена. Пустой секрет не даёт приложению стартовать: без ключа токены нельзя ни
 * выпустить, ни проверить.
 *
 * @param secret ключ HS256 в base64 (не короче 32 байт), переменная окружения {@code JWT_SECRET}
 * @param ttl срок жизни токена
 */
@Validated
@ConfigurationProperties("app.jwt")
public record JwtProperties(
    @NotBlank(message = "задайте переменную окружения JWT_SECRET (ключ HS256 в base64, от 32 байт)")
        String secret,
    @NotNull @DefaultValue("PT1H") Duration ttl) {}
