# ADR-010: Docker, compose, CI и CD

## Задание
CI/CD, Dockerfile и docker-compose, автоматический запуск тестов и проверка кода.

## Решение
- `Dockerfile` двухэтапный: `maven:3.9-eclipse-temurin-17` (сборка, зависимости отдельным слоем), затем
  `eclipse-temurin:17-jre-noble` (непривилегированный пользователь, `HEALTHCHECK` на `/actuator/health`).
- `docker-compose.yml`: `postgres:17-alpine` (volume, healthcheck) и `app` (`depends_on` с
  `condition: service_healthy`, `env_file: .env`, профиль `dev` с сидером). `docker compose up --build`
  поднимает стенд с демо-данными.
- `.github/workflows/ci.yml` на push и pull request в `main`: `mvn -B verify` (Spotless check, тесты с Testcontainers,
  JaCoCo check), артефакты с отчётом JaCoCo и jar; второй job собирает образ, поднимает `docker compose` с
  `.env` из примера и своим `JWT_SECRET` и проверяет `/actuator/health` и `GET /api/courses`.
- Проверка кода: Spotless (`check` в CI).
- `.github/workflows/release.yml` на тег `vX.Y.Z`: сверяет тег с версией в `pom.xml`, запускает `mvn -B verify` и
  публикует jar в GitHub Releases. Версия проекта 1.0.1, тег `v1.0.1`.

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| Деплой на сервер | своего сервера нет; доставка заканчивается готовым jar в Releases |
| Публикация образа в GHCR | пакет создаётся приватным, и его видимость нужно менять вручную; jar в Releases виден сразу |
| Checkstyle и PMD дополнительно | Spotless уже роняет сборку, второй линтер добавит шум |
| `services: postgres` в CI вместо Testcontainers | тесты тогда ходили бы в другую базу, чем локально |
