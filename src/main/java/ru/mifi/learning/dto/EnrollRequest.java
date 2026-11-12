package ru.mifi.learning.dto;

/** Тело записи на курс; {@code studentId} нужен только администратору. */
public record EnrollRequest(Long studentId) {}
