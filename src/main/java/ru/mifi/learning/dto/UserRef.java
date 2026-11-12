package ru.mifi.learning.dto;

/** Краткая ссылка на пользователя внутри других ответов: без e-mail и роли. */
public record UserRef(Long id, String name) {}
