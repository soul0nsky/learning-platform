package ru.mifi.learning.dto;

/** Промежуточная строка рейтинга: средний процент по оценённым заданиям курса. */
public record StudentAssignmentAverage(Long studentId, String name, Double average) {}
