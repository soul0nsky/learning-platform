# Архитектурные решения (ADR)

В каждой записи три части: требование задания, принятое решение и отклонённые варианты.

| № | Решение |
|---|---|
| [ADR-001](ADR-001-stack-and-versions.md) | Spring Boot 3.5 / Hibernate 6.6 / PostgreSQL 17 / Java 17 (release), Maven, один модуль |
| [ADR-002](ADR-002-domain-model.md) | 18 сущностей: 15 из задания + `Notification`, `LessonProgress`, `Certificate` |
| [ADR-003](ADR-003-one-to-one.md) | 1-1 всегда с владельцем по FK: `@MapsId` для профиля, `modules.quiz_id`, `certificates.enrollment_id` |
| [ADR-004](ADR-004-lazy-loading.md) | Всё LAZY, `open-in-view=false`, DTO из транзакции, загрузка через `@EntityGraph`, `JOIN FETCH` и проекции |
| [ADR-005](ADR-005-delete-policy.md) | Каскад только по структуре курса; данные студентов блокируют удаление (409); `@OnDelete` для зависимых строк |
| [ADR-006](ADR-006-jwt.md) | JWT HS256, Spring Security Resource Server, один секрет из `JWT_SECRET` |
| [ADR-007](ADR-007-domain-events.md) | Уведомления создаёт слушатель доменных событий в той же транзакции |
| [ADR-008](ADR-008-config-schema-seeds.md) | Профили dev/test/prod, схема через `ddl-auto`, идемпотентный Java-сидер, секреты в окружении |
| [ADR-009](ADR-009-testing.md) | Тесты на Testcontainers PostgreSQL (без H2), JaCoCo не ниже 90 % строк и 75 % ветвлений |
| [ADR-010](ADR-010-devops.md) | Двухэтапный Dockerfile, compose (PostgreSQL + приложение), GitHub Actions: Spotless, тесты, JaCoCo, сборка образа; релиз jar с автоматическим патчем |
| [ADR-011](ADR-011-architecture.md) | Слои по пакетам, интерфейсы сервисов, `AccessPolicy`, MapStruct, DTO-`record` |
