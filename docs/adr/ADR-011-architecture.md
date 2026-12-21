# ADR-011: Архитектура кода

## Задание
Разбить код на слои (entity, repository, service, web), соблюдать SOLID и DRY, избегать длинных методов и
классов.

## Решение
Слои по пакетам `ru.mifi.learning.{config, security, web, service, service.impl, repository, entity, dto, mapper,
exception, event, seed}`: `web` (контроллеры) зависит от `service` (интерфейсы), `service` от `repository`.
Сервис на агрегат (`CourseService`, `EnrollmentService`, `AssignmentService`, `QuizService`, `ReviewService`,
`AnalyticsService`, `UserService`). Правила доступа собраны в `AccessPolicy`, чтобы не повторять `if` в каждом
сервисе. Подсчёт теста выполняет `QuizScoringService`, чистый класс без зависимостей. DTO объявлены как `record`,
маппинг делает MapStruct. Поиск сущности или ответ 404 даёт один helper (`findOrThrow`). Конструкторы создаёт
`@RequiredArgsConstructor`, поля `private final`. Методы не длиннее 30 строк, классы не длиннее 200.

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| Пакеты по фичам (`course/`, `quiz/`) | задание прямо называет слои, по ним проще сверить код с заданием |
| Сервисы без интерфейсов | интерфейсы дают DIP и моки в unit-тестах ценой одного файла на сервис |
