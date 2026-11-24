# ADR-009: Тесты на Testcontainers PostgreSQL

Статус: принято.

## Контекст
Часть поведения проекта зависит от PostgreSQL: CHECK, `ON DELETE CASCADE`, имена ограничений.

## Решение
| Слой | Инструмент | Что |
|---|---|---|
| unit | JUnit 5, Mockito, AssertJ | `QuizScoringService`, правила сервисов (дубли, роли, сохраняемые поля) |
| репозитории | `@DataJpaTest`, `@AutoConfigureTestDatabase(replace = NONE)`, Testcontainers | схема, каскады, UNIQUE, ON DELETE, запросы, LIE, N+1 |
| сервисы | `@SpringBootTest`, Testcontainers | сценарии через транзакции и события |
| web | `@SpringBootTest`, MockMvc, `jwt()` | коды 200, 201, 204, 400, 401, 403, 404, 409, 422 и формат `ErrorDto` |

Один контейнер на JVM: статическое поле `@ServiceConnection PostgreSQLContainer` в интерфейсе `PostgresContainer`,
запуск в static-блоке. Бин в `@TestConfiguration` живёт столько же, сколько контекст, а у
`@DataJpaTest` и `@SpringBootTest` контексты разные, и контейнеров стало бы несколько. Порог покрытия: JaCoCo
не ниже 90 % строк и 75 % ветвлений, `jacoco:check` роняет сборку ниже порога. Тесты пишутся по схеме arrange / act / assert,
имена `method_condition_result`.

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| H2 | другой диалект: CHECK, ON DELETE и имена ограничений ведут себя иначе, тесты не доказывают поведение на PostgreSQL |
| H2 вместе с Testcontainers | два поведения и двойная настройка |
