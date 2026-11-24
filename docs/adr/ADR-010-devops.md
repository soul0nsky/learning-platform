# ADR-010: Docker, compose, CI

Статус: принято.

## Контекст
Задание требует CI/CD, Dockerfile и docker-compose, автоматический запуск тестов и проверку кода.

## Решение
- `Dockerfile` двухэтапный: `maven:3.9-eclipse-temurin-17` (сборка, зависимости отдельным слоем), затем
  `eclipse-temurin:17-jre-noble` (непривилегированный пользователь, `HEALTHCHECK` на `/actuator/health`).
- `docker-compose.yml`: `postgres:17-alpine` (volume, healthcheck) и `app` (`depends_on` с
  `condition: service_healthy`, `env_file: .env`, профиль `dev` с сидером). `docker compose up --build`
  даёт стенд, готовый к проверке.
- `.github/workflows/ci.yml` на push и pull request в `main`: `mvn -B verify` (Spotless check, тесты с Testcontainers,
  JaCoCo check), артефакт с отчётом JaCoCo; второй job собирает образ, поднимает `docker compose` с
  `.env` из примера и своим `JWT_SECRET` и проверяет `/actuator/health` и `GET /api/courses`.
- Проверка кода: Spotless (`check` в CI).

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| CD (деплой) | деплоить некуда; требование закрывает сборка образа |
| Checkstyle и PMD дополнительно | Spotless уже гейт, второй линтер добавит шум |
| `services: postgres` в CI вместо Testcontainers | тесты тогда ходили бы в другую базу, чем локально |
