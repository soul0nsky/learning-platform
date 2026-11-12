# ADR-011: Архитектура кода

Статус: принято.

## Контекст
Задание требует слоистую структуру, SOLID, DI, DRY и небольшие классы.

## Решение
Слои по пакетам `ru.mifi.learning.{config, security, web, service, service.impl, repository, entity, dto, mapper,
exception, event, seed}`: `web` (контроллеры) зависит от `service` (интерфейсы), `service` от `repository`.
Сервис на агрегат (`CourseService`, `EnrollmentService`, `AssignmentService`, `QuizService`, `ReviewService`,
`AnalyticsService`, `UserService`). Правила доступа собраны в `AccessPolicy`, а не размазаны по `if` в каждом
сервисе. Подсчёт теста выполняет `QuizScoringService`, чистый класс без зависимостей. DTO это `record`, маппинг
делает MapStruct. Поиск сущности или ответ 404 дают один helper (`findOrThrow`). Конструкторы создаёт
`@RequiredArgsConstructor`, поля `private final`. Методы не длиннее 30 строк, классы не длиннее 200.

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| Пакеты по фичам (`course/`, `quiz/`) | задание требует слои, проверяющему проще сверить |
| Сервисы без интерфейсов | интерфейсы дают DIP и моки в unit-тестах ценой одного файла на сервис |
