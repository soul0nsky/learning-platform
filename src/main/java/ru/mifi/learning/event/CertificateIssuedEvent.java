package ru.mifi.learning.event;

import java.util.UUID;

/** Курс завершён, сертификат выдан. */
public record CertificateIssuedEvent(
    Long certificateId, Long studentId, Long courseId, String courseTitle, UUID code) {}
