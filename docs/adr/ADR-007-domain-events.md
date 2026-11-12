# ADR-007: Уведомления через доменные события

Статус: принято.

## Контекст
Запись на курс, оценка, создание задания, прохождение теста и сертификат должны порождать уведомления, а
сервисы не должны знать об уведомлениях.

## Решение
Сервисы публикуют события (`StudentEnrolledEvent`, `AssignmentCreatedEvent`, `SubmissionGradedEvent`,
`QuizPassedEvent`, `CertificateIssuedEvent`) через `ApplicationEventPublisher`. `NotificationListener`
(`@EventListener`, та же транзакция) создаёт `Notification`. Откат бизнес-операции откатывает и уведомление.

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| Прямой вызов `notificationService` из каждого сервиса | связность, дублирование |
| `@TransactionalEventListener(AFTER_COMMIT)` и `REQUIRES_NEW` | подходит для e-mail (внешний побочный эффект), а для строки в той же БД это лишняя транзакция |
| E-mail | нужен SMTP-сервер; уведомления в приложении показывают то же без внешней зависимости (README, «Ограничения») |
