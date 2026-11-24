# Отчёт о тестировании

## Как запустить

```bash
mvn verify                          # нужен запущенный Docker: Testcontainers поднимает PostgreSQL 17
open target/site/jacoco/index.html  # отчёт покрытия
```

`mvn verify` проверяет стиль (Spotless), запускает все тесты и проверяет покрытие.
Если покрытие строк ниже 90 % или ветвлений ниже 75 %, сборка падает (`jacoco:check`, `haltOnFailure=true`). Те же шаги выполняет CI
на push и pull request в `main`.

## Итог

| Показатель | Значение |
|---|---|
| Тестов | **369**, падений 0, ошибок 0, пропущено 0 |
| Тестовых классов | 46 |
| Покрытие строк / ветвлений / инструкций | 96,4 % / 81,2 % / 97,5 % |
| Время прогона тестов | ≈ 80 с, весь `mvn verify` ≈ 85 с (один контейнер PostgreSQL на весь прогон) |

![Результат прогона: 369 тестов, все зелёные](img/tests-green.png)

![Покрытие JaCoCo по пакетам](img/coverage.png)

## Что покрыто

### Unit-тесты (без Spring и базы, 52)

| Класс | Что проверяет |
|---|---|
| `QuizScoringServiceTest` | подсчёт баллов SINGLE и MULTIPLE «всё или ничего»: всё верно, частично, лишний или недостающий вариант, пусто, вес вопросов, округление процента вниз |
| `service.unit.EnrollmentServiceImplTest` | роль не студент (422), дубль (409), событие записи публикуется один раз, админ без `studentId` (400) |
| `service.unit.ProgressServiceImplTest` | сертификат при неполном прогрессе (409), повторная отметка урока не пишет в базу |
| `service.unit.ReviewServiceImplTest` | сохраняемый отзыв несёт оценку и текст запроса, повторный отзыв (409), удаление чужого отзыва запрещено |
| `GlobalExceptionHandlerTest` | статус, код и формат тела ошибки для каждого исключения |
| `JwtRoundTripTest` | выпуск токена HS256 и проверка тем же ключом, чужой ключ отклоняется, короткий секрет даёт понятную ошибку |
| `ProgressPercentTest` | процент прогресса, 0 уроков |

### Интеграционные тесты (PostgreSQL в Testcontainers, 317)

| Группа | Классы | Что доказывает |
|---|---|---|
| Схема | `SchemaIT` | 20 таблиц, внешние ключи, индексы на них, именованные UNIQUE, CHECK из Bean Validation, `ON DELETE CASCADE` |
| Сущности | `BaseEntityEqualityIT` | `equals`/`hashCode` сущности и её Hibernate-прокси |
| Репозитории (CRUD) | `CourseRepositoryIT`, `CourseModuleRepositoryIT`, `EnrollmentRepositoryIT`, `SubmissionRepositoryIT`, `QuizRepositoryIT`, `CourseReviewRepositoryIT`, `ProfileRepositoryIT`, `UserRepositoryIT` | создание, чтение, изменение и удаление; каскад сохранения структуры курса; нарушения уникальности |
| Ограничения и коды | `ConstraintMappingIT` | дубль в обход сервиса для каждого `uk_*` даёт свой код 409; имена в карте существуют в схеме |
| Ленивая загрузка | `LazyLoadingIT`, `NPlusOneIT` | `LazyInitializationException` и 4 способа его избежать; N+1 и его исправление ([lazy-loading.md](lazy-loading.md)) |
| Сервисы | `CourseServiceIT`, `UserServiceIT`, `EnrollmentServiceIT`, `AnalyticsServiceIT` | число SQL-запросов не растёт с данными; 5 параллельных записей одного студента дают ровно одну; аналитика сверена с числами, посчитанными вручную |
| REST | `*ControllerIT` + `SecurityErrorsIT` | успешный сценарий и ошибки, которые у эндпойнта бывают (400, 401, 403, 404, 409, 422); `Location` из ответа 201 открывается `GET`; формат ошибок 401/403 |
| Сквозные сценарии | `AssignmentFlowIT`, `QuizFlowIT`, `NotificationFlowIT` | преподаватель создаёт задание, студент сдаёт, преподаватель оценивает, студент видит балл; прохождение теста и результаты; уведомление на каждое событие, при откате операции уведомления нет |
| Демо-данные | `DemoDataSeederIT` | наполнение, повторный запуск без дублей, вход демо-учёткой |
| Контекст | `ApplicationContextIT` | приложение поднимается с профилем test |

## Как устроены тесты

- **PostgreSQL, не H2.** Тесты проверяют настоящие ограничения, `ON DELETE CASCADE` и имена ограничений
  PostgreSQL. На H2 часть этого вела бы себя иначе (ADR-009).
- **Один контейнер на прогон.** Интерфейс `PostgresContainer` держит статический контейнер со `@ServiceConnection`,
  Spring переиспользует контекст.
- **Очистка.** Web-тесты коммитят данные, поэтому `AbstractIntegrationTest` после каждого теста делает `TRUNCATE … RESTART IDENTITY CASCADE`.
- **Счётчик запросов.** В профиле test включён `hibernate.generate_statistics`. Тесты сбрасывают статистику и
  проверяют `getPrepareStatementCount()`.
- **Читаемость.** Имена: `метод_условие_результат`, `@DisplayName` на русском, тела по схеме arrange / act / assert.
