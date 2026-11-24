# Модули (пакеты) приложения

Исходники лежат в `src/main/java/ru/mifi/learning`, пакеты разбиты по слоям, а не по фичам
([ADR-011](adr/ADR-011-architecture.md)). Точка входа: `LearningPlatformApplication`.

## Слои и направление зависимостей

```mermaid
flowchart LR
  web --> service --> repository --> entity
  service --> mapper --> dto
  service --> security
  service -- события --> event --> repository
  seed --> service
```

`config`, `security` и `exception` используются всеми слоями.

- `web` знает только интерфейсы из `service` и `dto`; репозиториев и сущностей в контроллерах нет, из `entity` берутся только enum (`Role`, `EnrollmentStatus`, `SubmissionStatus`) как параметры фильтров.
- `service.impl` работает с `repository`, `entity`, `mapper`, `security` и публикует `event`; наружу отдаёт
  только DTO ([ADR-004](adr/ADR-004-lazy-loading.md)).
- `repository` и `entity` не знают о слоях выше. Исключение: JPQL-проекции в репозиториях строят `dto`
  (`select new ru.mifi.learning.dto...`), поэтому `repository` зависит от нескольких record-ов из `dto`.
- `event` стоит особняком: сервисы публикуют события, `NotificationListener` создаёт уведомления через
  репозитории ([ADR-007](adr/ADR-007-domain-events.md)); сервисы о нём не знают.
- `seed` наполняет базу вызовами сервисов, а не репозиториев, поэтому проходят те же бизнес-проверки и события, что у API; Bean Validation и `@PreAuthorize` стоят на контроллерах, их сидер не проходит.

Сводка пакетов:

| Пакет | Классов | Назначение |
|---|---|---|
| `config` | 1 | Описание OpenAPI |
| `security` | 8 | JWT, цепочка фильтров, правила «чей ресурс» |
| `exception` | 12 | Иерархия бизнес-ошибок и формат ответа |
| `entity` | 26 | 18 сущностей JPA, 5 перечислений, `@Embeddable`, 2 предка |
| `repository` | 18 | Spring Data JPA и запросы-проекции |
| `dto` | 69 | Тела запросов и ответов (`record`) |
| `dto.validation` | 2 | Проверка длины пароля в байтах UTF-8 |
| `mapper` | 11 | MapStruct: сущности в DTO |
| `service` | 17 интерфейсов | Контракты бизнес-операций |
| `service.impl` | 26 | Реализации, помощники доступа и подсчётов |
| `event` | 6 | Доменные события и слушатель |
| `web` | 19 | 18 REST-контроллеров и разбор параметров страницы |
| `seed` | 8 | Идемпотентный сидер демо-данных |

---

## `config`

Конфигурация, не относящаяся к безопасности и данным.

| Класс | Что делает |
|---|---|
| `OpenApiConfig` | Бин `OpenAPI`: заголовок «Learning Platform API» v1, схема безопасности `bearerAuth` (HTTP bearer, формат JWT) и требование её по умолчанию, поэтому в Swagger UI есть кнопка Authorize |

- Остальные параметры (профили, `ddl-auto`, секреты, флаги сидера) лежат не в Java, а в
  `application.yml` и `application-{dev,prod}.yml`, значения берутся из переменных окружения
  ([ADR-008](adr/ADR-008-config-schema-seeds.md)). Пароль и секрет JWT по умолчанию пусты.

## `security`

JWT-аутентификация и авторизация поверх Spring Security Resource Server
([ADR-006](adr/ADR-006-jwt.md)).

| Класс | Что делает |
|---|---|
| `JwtProperties` | `@ConfigurationProperties("app.jwt")`: `secret` (base64, `@NotBlank`) и `ttl` (по умолчанию `PT1H`); без секрета приложение не стартует |
| `JwtConfig` | Бины `SecretKey` (проверка base64 и длины не меньше 32 байт), `JwtEncoder`/`JwtDecoder` на HS256, `JwtAuthenticationConverter` (клейм `roles` в `ROLE_*`), `BCryptPasswordEncoder` |
| `JwtService` | Выпуск токена: `sub` = id пользователя, клеймы `email` и `roles`, срок `ttl`; заголовок HS256 задан явно. Возвращает `TokenResponse`. Refresh-токенов нет |
| `SecurityConfig` | `SecurityFilterChain`: CSRF выключен, сессии `STATELESS`, `@EnableMethodSecurity`. Публичны `POST /api/auth/register`, `POST /api/auth/login`, GET каталога (курсы, отзывы, урок, категории, теги), Swagger и `/actuator/health`; остальное требует токена |
| `CurrentUser` | Id и роль текущего пользователя из `JwtAuthenticationToken`; на анониме бросает `UnauthorizedException` (401), а не NPE |
| `AccessPolicy` | Правила «чей ресурс», которым нужна БД: `requireSelfOrAdmin`, `requireCourseTeacherOrAdmin` (403 `NOT_COURSE_TEACHER`), `requireEnrolled` (403 `NOT_ENROLLED`) |
| `RestAuthenticationEntryPoint` | 401 в формате `ErrorDto` для неаутентифицированных запросов |
| `SecurityErrorWriter` | Пишет `ErrorDto` в `HttpServletResponse` напрямую: фильтры работают до контроллеров и `@RestControllerAdvice` их не видит |

- Один секрет HS256 на выпуск и проверку, потому что токены выдаёт и проверяет одно приложение (ADR-006).
- Роль проверяется на контроллерах через `@PreAuthorize`, а ресурсные правила («это твой курс», «ты записан»)
  собраны в одном классе `AccessPolicy`, а не размазаны `if` по сервисам ([ADR-011](adr/ADR-011-architecture.md)).
- Ошибки фильтров и ошибки контроллеров имеют один формат `ErrorDto`.

## `exception`

Ошибки: бизнес-исключение несёт HTTP-статус, машинный код и сообщение.

| Класс | Что делает |
|---|---|
| `ApiException` | Абстрактная база (`RuntimeException`): `status`, `code`, `message` |
| `NotFoundException` | 404, код из имени сущности: `COURSE_NOT_FOUND` |
| `BusinessRuleException` | 400 |
| `UnauthorizedException` | 401 |
| `ForbiddenActionException` | 403 |
| `ConflictException` | 409 |
| `UnprocessableException` | 422 |
| `ErrorDto`, `FieldErrorDto` | Тело ошибки: `timestamp`, `status`, `error` (код), `message`, `path`, `fieldErrors` |
| `ErrorResponses` | Пакетный помощник сборки `ResponseEntity<ErrorDto>` |
| `GlobalExceptionHandler` | `@RestControllerAdvice`: переводит исключения в `ErrorDto` (таблица ниже) |
| `ConstraintErrorCodes` | Имя ограничения БД в код 409 (`uk_users_email` даёт `EMAIL_TAKEN`); неизвестное имя даёт `CONSTRAINT_VIOLATION` |

Что обрабатывает `GlobalExceptionHandler`:

| Исключение | Статус и код |
|---|---|
| `ApiException` | статус и код из исключения |
| `MethodArgumentNotValidException`, `HandlerMethodValidationException`, `ConstraintViolationException` | 400 `VALIDATION_FAILED` + список `fieldErrors` |
| `HttpMessageNotReadableException` | 400 `MALFORMED_REQUEST` |
| `MethodArgumentTypeMismatchException`, `MissingServletRequestParameterException` | 400 `BAD_PARAMETER` |
| `BadCredentialsException` | 401 `BAD_CREDENTIALS` |
| `AuthenticationException` | 401 `UNAUTHORIZED` |
| `AccessDeniedException` | 401 `UNAUTHORIZED` для анонима, иначе 403 `FORBIDDEN` |
| `NoResourceFoundException` | 404 `NOT_FOUND` |
| `HttpRequestMethodNotSupportedException` | 405 `METHOD_NOT_ALLOWED` |
| `DataIntegrityViolationException` | 409, код из `ConstraintErrorCodes` |
| `ObjectOptimisticLockingFailureException` | 409 `STALE_VERSION` |
| любое другое | 500 `INTERNAL_ERROR` (без деталей наружу) |

## `entity`

18 сущностей JPA, перечисления и общие предки. Подробные таблицы, ER-диаграмма и каскады в
[model.md](model.md); решения в [ADR-002](adr/ADR-002-domain-model.md),
[ADR-003](adr/ADR-003-one-to-one.md), [ADR-005](adr/ADR-005-delete-policy.md).

| Группа | Классы | Что делает |
|---|---|---|
| Предки | `Auditable`, `BaseEntity` | `Auditable` (`@MappedSuperclass`): `created_at`/`updated_at` и `equals`/`hashCode` по id с учётом прокси. `BaseEntity`: добавляет `id` (`IDENTITY`). `Profile` наследует `Auditable`, так как его ключ задаёт `@MapsId` |
| Пользователи | `User`, `Profile`, `ContactInfo`, `Role` | Пользователь с ролью `STUDENT`/`TEACHER`/`ADMIN`; профиль 1-1 с общим ключом (`@MapsId`); `ContactInfo` это `@Embeddable` (телефон, Telegram, город) в таблице профиля |
| Каталог | `Category`, `Tag`, `Course` | Категория, тег (обратная сторона M-M), курс: владелец связи с тегами (`course_tag`), `@Version`, каскад на модули |
| Структура курса | `CourseModule`, `Lesson`, `Assignment` | Модуль (не `Module`: имя затеняет `java.lang.Module`), урок, задание; цепочка с каскадом `ALL` + `orphanRemoval` |
| Тесты | `Quiz`, `Question`, `AnswerOption`, `QuestionType` | Тест (владелец 1-1 модуль, обратного поля нет), вопросы (`SINGLE_CHOICE`/`MULTIPLE_CHOICE`), варианты |
| Обучение | `Enrollment`, `EnrollmentStatus`, `LessonProgress`, `Submission`, `SubmissionStatus`, `QuizSubmission`, `CourseReview` | Запись на курс (`ACTIVE`/`COMPLETED`), отметка пройденного урока, решение (`SUBMITTED`/`GRADED`), попытка теста с выбранными вариантами, отзыв |
| Прочее | `Certificate`, `Notification`, `NotificationType` | Сертификат (он владелец 1-1 с записью), уведомление пяти типов (`ENROLLED`, `ASSIGNMENT_CREATED`, `SUBMISSION_GRADED`, `QUIZ_PASSED`, `CERTIFICATE_ISSUED`) |

- Все `@ManyToOne`, `@OneToOne` и коллекции объявлены `LAZY`, EAGER нигде ([ADR-004](adr/ADR-004-lazy-loading.md)).
- Связи 1-1: владелец всегда тот, у кого внешний ключ; обратного поля нет в `User` (профиль), `Quiz`
  (модуль) и `Enrollment` (сертификат) ([ADR-003](adr/ADR-003-one-to-one.md)).
- Каскад ORM только по композиции структуры курса; данные студентов каскадом не удаляются. Зависимые строки
  `Profile`, `Notification`, `LessonProgress` удаляет база через `@OnDelete(CASCADE)`
  ([ADR-005](adr/ADR-005-delete-policy.md)).
- Двусторонние связи с каскадом ведутся методами-помощниками (`Course.addModule`, `addTag`, `removeTag` и т. п.).

## `repository`

Spring Data JPA: 17 интерфейсов, по одному на сущность, кроме `AnswerOption` (варианты ответа сохраняются каскадом
вместе с вопросом), `ProfileRepository` без собственных методов, и один класс аналитики. Какой метод что грузит, решает репозиторий ([ADR-004](adr/ADR-004-lazy-loading.md), числа запросов
в [lazy-loading.md](lazy-loading.md)).

| Класс | Что делает |
|---|---|
| `UserRepository` | Поиск по e-mail, `existsByEmail`, страница по роли |
| `CourseRepository` | Каталог `findAll(Specification, Pageable)` с графом `category`+`teacher`; `findWithModulesById`, `findDetailsById` (граф с модулями и тестом); `findAllWithTagsByIdIn` (`join fetch` тегов); `existsByCategoryId`, `existsByTeacherId` |
| `CourseModuleRepository` | Модули курса по порядку, `nextOrderIndex`, графы `course`/`quiz`, поиск модуля по тесту (`findByQuizId`, `findWithCourseAndQuizByQuizId`) |
| `LessonRepository` | Уроки модулей одним запросом (`ModuleIdIn`), граф с модулем и курсом, `nextOrderIndex` |
| `AssignmentRepository`, `SubmissionRepository` | Задания урока; решения со студентом/заданием в графе, максимальная оценка по заданию, `exists*`-проверки для блокировки удаления |
| `QuizRepository`, `QuestionRepository` | Тест с вопросами; вопросы с вариантами (одна коллекция в графе); вопрос с тестом и вариантами |
| `QuizSubmissionRepository` | Счётчик попыток, страницы попыток теста/студента, `exists*` по тесту, модулю и курсу, лучшие проценты студента по курсу |
| `EnrollmentRepository` | Запись по студенту и курсу, страницы, граф с курсом и преподавателем; проекции `findStudentsOfCourse` и `findCoursesOfStudent` с прогрессом подзапросами в `SELECT` |
| `LessonProgressRepository` | Проверка «урок пройден», число уроков курса, принадлежность урока курсу |
| `CertificateRepository` | Поиск по записи; проекция сертификатов студента в `CertificateResponse` |
| `CourseReviewRepository` | Проверка дубля отзыва, страница отзывов с автором в графе |
| `NotificationRepository` | Страницы уведомлений получателя (все/непрочитанные), поиск «своего» уведомления, счётчик непрочитанных, id студентов курса |
| `CategoryRepository`, `TagRepository` | Проверка занятости имени; для тегов нативный `delete from course_tag` (`detachFromCourses`), так как со стороны тега Hibernate связующие строки не чистит |
| `ProfileRepository` | Чтение профиля по ключу (= id пользователя) |
| `AnalyticsQueries` | Класс на `EntityManager`: пять JPQL-запросов `select new ...` для аналитики, сущности не загружаются |

- Чтение списков - либо `@EntityGraph` по to-one связям, либо `join fetch`, либо DTO-проекция; в одном графе не
  больше одной коллекции, постраничные запросы с `join fetch` коллекции не используются (ADR-004).
- Проверки наличия данных студентов (`exists*`) нужны для 409 вместо каскадного удаления
  ([ADR-005](adr/ADR-005-delete-policy.md)).

## `dto`

Тела запросов и ответов это `record` ([ADR-011](adr/ADR-011-architecture.md)). Запросы несут Bean Validation
(`@NotBlank`, `@Size`, `@Min` и др.); сущности наружу не выходят ([ADR-004](adr/ADR-004-lazy-loading.md)).
Классы сгруппированы по агрегатам.

| Агрегат | Классы | Что делает |
|---|---|---|
| Общие | `PageResponse<T>`, `UserRef` | Страница (`content`, `page`, `size`, `totalElements`, `totalPages`); краткая ссылка на пользователя без e-mail и роли |
| Аутентификация и пользователи | `RegisterRequest`, `LoginRequest`, `TokenResponse`, `CreateUserRequest`, `UpdateUserRequest`, `UserResponse` | Регистрация, вход, выданный токен, создание и частичное изменение пользователя |
| Профиль | `ProfileRequest`, `ProfileResponse`, `ContactInfoDto` | Профиль и контакты |
| Каталог | `CategoryRequest/Response`, `TagRequest/Response`, `CourseCreateRequest`, `CourseUpdateRequest`, `CourseTagsRequest/Response`, `CourseSummary`, `CourseDetails`, `ModuleDetails`, `LessonSummary`, `QuizRef` | Категории, теги, курс; `CourseUpdateRequest` несёт `version` для оптимистичной проверки; `CourseDetails` содержит курс со структурой |
| Структура курса | `ModuleRequest/UpdateRequest/Response`, `LessonRequest/UpdateRequest/Response` | Модули и уроки |
| Задания и решения | `AssignmentRequest`, `AssignmentUpdateRequest`, `AssignmentResponse`, `SubmissionRequest`, `SubmissionResponse`, `GradeRequest` | Задания, отправка и оценка решений |
| Тесты | `QuizRequest`, `QuizResponse`, `QuizView`, `QuizContent`, `QuizUpsertResult`, `QuestionRequest/UpdateRequest/Response/View`, `AnswerOptionRequest/Response/View`, `TakeQuizRequest`, `QuizResultResponse`, `QuizSubmissionResponse` | Тест, вопросы, варианты и попытки. `QuizContent` это sealed-интерфейс над `QuizResponse` (с верными ответами, для преподавателя) и `QuizView` (без них, для студента) |
| Записи и прогресс | `EnrollRequest`, `EnrollmentResponse`, `ProgressResponse`, `ProgressPercent`, `CertificateResponse`, `StudentInCourse`, `CourseOfStudent` | Запись, прогресс (`ProgressPercent` считает процент с округлением вниз), сертификат, строки списков «студенты курса» и «курсы студента» |
| Отзывы и уведомления | `ReviewRequest`, `ReviewResponse`, `NotificationResponse`, `NotificationReadRequest` | Отзывы; уведомления (в PATCH допустимо только `read = true`) |
| Аналитика | `CourseStats`, `CoursePerformance`, `StudentPerformance`, `StudentAssignmentAverage`, `StudentQuizBest`, `CourseQuizBest`, `TopStudent` | Результаты JPQL-проекций и итоги аналитики |

- Часть DTO одновременно служит целевыми типами проекций репозиториев (`StudentInCourse`, `CourseOfStudent`,
  `CertificateResponse`, `CourseStats` и др.): строка собирается одним SQL без загрузки сущностей.

## `mapper`

MapStruct (`componentModel = "spring"`), из сущностей в DTO ([ADR-011](adr/ADR-011-architecture.md)). Мапперы
вызываются только внутри транзакции сервиса: они читают ленивые связи, но структуру курса и коллекции вопросов
сами не обходят - сервис передаёт их загруженными ([ADR-004](adr/ADR-004-lazy-loading.md)).

| Класс | Что делает |
|---|---|
| `UserMapper` | `User` в `UserResponse` |
| `ProfileMapper` | `Profile` в `ProfileResponse`, обновление из `ProfileRequest` через `@MappingTarget`; `ContactInfo` и `ContactInfoDto` вручную: встраиваемый объект может прийти `null` |
| `CategoryMapper`, `TagMapper` | `Category` и `Tag` в ответы |
| `CourseMapper` | Курс (`CourseSummary`, `CourseDetails`), модуль, урок, `UserRef`, `QuizRef`; теги в стабильном порядке по имени; использует `CategoryMapper` и `TagMapper` |
| `AssignmentMapper` | `Assignment` и `Submission` в ответы; id и имена берутся из прокси/графа |
| `QuizMapper` | Вопросы, варианты и тест в двух видах: `toResponse` (с верными ответами) и `toView` (без), результат и попытка |
| `EnrollmentMapper` | `Enrollment` в `EnrollmentResponse`; id курса и студента берутся у прокси без запроса |
| `CertificateMapper` | `Certificate` в `CertificateResponse` |
| `ReviewMapper` | `CourseReview` в `ReviewResponse` с автором как `UserRef` |
| `NotificationMapper` | `Notification` в `NotificationResponse` |

## `service` и `service.impl`

Пакет `service` содержит 17 интерфейсов (DIP, моки в unit-тестах), `service.impl` реализации с
`@Transactional` на методах: чтение с `readOnly = true`, запись в обычной транзакции. Сервис на агрегат
([ADR-011](adr/ADR-011-architecture.md)); DTO собирается внутри транзакции
([ADR-004](adr/ADR-004-lazy-loading.md)).

### Помощники (`service.impl`, без интерфейсов)

| Класс | Что делает |
|---|---|
| `EntityFinder` | `findOrThrow(repository, id, "Course")`: «найти или 404» для всех сервисов (`COURSE_NOT_FOUND`) |
| `AssignmentAccess` | Задание вместе с курсом; `requireReader`: администратор всегда, преподаватель своего курса, студент записанный |
| `QuizAccess` | Тест вместе с модулем и курсом; права автора и читателя; `requireUnlocked` (409 `QUIZ_LOCKED`) |
| `CourseDeletionGuard` | Проверки перед удалением курса, модуля, урока: если данные студентов есть, 409 |
| `CourseReferenceResolver` | Преподаватель по id (404/422 `NOT_A_TEACHER`) и теги по id (404 `TAG_NOT_FOUND`) |
| `CourseSpecifications` | `Specification` фильтра каталога: категория, преподаватель, тег, подстрока названия (с экранированием `%`, `_`) |
| `QuestionAssembler` | Сборка вариантов вопроса и проверка формы (`INVALID_QUESTION`) |
| `QuizScoringService` | Чистый подсчёт баллов теста без репозиториев; процент округляется вниз; вопрос засчитывается целиком или не засчитывается |
| `Averages` | Округление до двух знаков (половина вверх) и усреднение для аналитики |

### Сервисы, бизнес-правила и коды ошибок

Коды взяты из исключений в коде реализаций. Ошибки `*_NOT_FOUND` (404) возникают во всех сервисах и ниже не
перечислены, кроме особых случаев. 403 `NOT_COURSE_TEACHER` и `NOT_ENROLLED` выдаёт `AccessPolicy`.

| Сервис | Правила | Коды |
|---|---|---|
| `AuthService` (`AuthServiceImpl`) | Регистрация делегируется `UserService` (роль только `STUDENT`); вход: e-mail нормализуется, одинаковый ответ на «нет e-mail» и «неверный пароль» | 401 `BAD_CREDENTIALS` |
| `UserService` (`UserServiceImpl`) | Регистрация и создание пользователя вместе с пустым профилем в одной транзакции; e-mail приводится к нижнему регистру и уникален; свои данные или администратор; роль меняет только администратор; удаление запрещено, если есть курсы, записи, решения, попытки или отзывы | 409 `EMAIL_TAKEN`, 409 `USER_HAS_DATA`; `AccessDeniedException` (403 `FORBIDDEN`) при смене роли не администратором |
| `ProfileService` (`ProfileServiceImpl`) | Читает и меняет сам пользователь или администратор; `put` создаёт профиль, если его нет | - |
| `CategoryService` (`CategoryServiceImpl`) | Имя категории уникально, при переименовании своё имя конфликтом не считается; категория с курсами не удаляется | 409 `NAME_TAKEN`, 409 `CATEGORY_IN_USE` |
| `TagService` (`TagServiceImpl`) | Имя тега уникально; удаление сначала снимает тег со всех курсов | 409 `NAME_TAKEN` |
| `CourseService` (`CourseServiceImpl`) | Каталог с фильтрами и страницами; преподаватель создаёт курс себе, администратор обязан указать преподавателя (роль `TEACHER`); правит и удаляет преподаватель курса или администратор; версия из запроса должна совпасть с текущей; удаление курса с данными студентов запрещено; замена набора тегов | 400 `TEACHER_ID_REQUIRED`, 422 `NOT_A_TEACHER`, 409 `STALE_VERSION`, 409 `COURSE_HAS_LEARNING_DATA`; `AccessDeniedException` при создании курса за другого преподавателя |
| `CourseContentService` (`CourseContentServiceImpl`) | Модули и уроки: правит преподаватель курса или администратор; индекс порядка назначается следом за последним; модуль и урок с решениями, попытками теста или прогрессом не удаляются | 409 `HAS_LEARNING_DATA` |
| `EnrollmentService` (`EnrollmentServiceImpl`) | Студент записывает себя, администратор указывает студента; записать можно только `STUDENT`; отписывает сам студент, преподаватель курса или администратор, завершённый курс отписать нельзя; список студентов курса видит преподаватель или администратор, курсы студента сам студент или администратор. Публикует `StudentEnrolledEvent` | 400 `STUDENT_ID_REQUIRED`, 422 `NOT_A_STUDENT`, 409 `ALREADY_ENROLLED`, 409 `ENROLLMENT_COMPLETED` |
| `ProgressService` (`ProgressServiceImpl`) | Урок отмечает только владелец записи, урок должен принадлежать курсу записи, повтор идемпотентен; сертификат выдаёт преподаватель курса или администратор, только когда пройдены все уроки (курс без уроков не считается пройденным); итоговая оценка равна среднему лучших процентов по тестам курса, без попыток 100. Публикует `CertificateIssuedEvent` | 403 `NOT_ENROLLED` (чужая запись), 400 `LESSON_NOT_IN_COURSE`, 409 `ALREADY_COMPLETED`, 409 `COURSE_NOT_FINISHED` |
| `AssignmentService` (`AssignmentServiceImpl`) | Создаёт, правит, удаляет преподаватель курса или администратор; читают также записанные студенты; нельзя снизить максимум ниже уже выставленной оценки; задание с решениями не удаляется. Публикует `AssignmentCreatedEvent` | 409 `HAS_LEARNING_DATA`, 409 `MAX_SCORE_BELOW_GRADES` |
| `SubmissionService` (`SubmissionServiceImpl`) | Отправляет записанный студент, одно решение на задание; оценивает преподаватель курса или администратор, не больше максимума задания; список решений задания видит преподаватель или администратор, «мои решения» сам студент или администратор. Публикует `SubmissionGradedEvent` | 409 `ALREADY_SUBMITTED`, 400 `SCORE_OUT_OF_RANGE` |
| `QuizService` (`QuizServiceImpl`) | `PUT` создаёт тест модуля или заменяет его параметры (порог по умолчанию задан константой); удаление теста с попытками запрещено; читает студент курса (без верных ответов), преподаватель курса и администратор (с ними) | 409 `QUIZ_LOCKED`, 404 `QUIZ_NOT_FOUND` при удалении несуществующего теста |
| `QuestionService` (`QuestionServiceImpl`) | Вопросы и варианты правит преподаватель курса или администратор; хотя бы один верный вариант, у `SINGLE_CHOICE` ровно один; после первой попытки любая правка заблокирована | 400 `INVALID_QUESTION`, 409 `QUIZ_LOCKED` |
| `QuizAttemptService` (`QuizAttemptServiceImpl`) | Проходит тест записанный студент; лимит попыток проверяется до подсчёта баллов; ответ про чужой вопрос или вариант отклоняется; балл считает `QuizScoringService`; при прохождении порога публикуется `QuizPassedEvent`; попытки теста видит преподаватель или администратор, попытки студента сам студент или администратор | 409 `QUIZ_EMPTY`, 409 `ATTEMPTS_EXCEEDED`, 400 `INVALID_ANSWER` |
| `ReviewService` (`ReviewServiceImpl`) | Отзыв оставляет записанный студент, один на курс; удаляет автор или администратор; отзывы курса читаются страницами | 409 `ALREADY_REVIEWED` |
| `NotificationService` (`NotificationServiceImpl`) | Только свои уведомления; поиск сразу по получателю, поэтому чужое уведомление неотличимо от несуществующего. Создаёт уведомления не сервис, а `NotificationListener` | 404 `NOTIFICATION_NOT_FOUND` |
| `AnalyticsService` (`AnalyticsServiceImpl`) | Статистику курса и топ студентов видит преподаватель курса или администратор, успеваемость студента сам студент или администратор. Запросы идут через `AnalyticsQueries`, округление и среднее считает `Averages` | - |

- Конфликт ограничения ловится `saveAndFlush` внутри метода (запись, отметка урока, попытка теста), чтобы гонка
  дала предсказуемый 409, а не ошибку при коммите.
- Удаление структуры курса блокируется данными студентов, а не каскадом
  ([ADR-005](adr/ADR-005-delete-policy.md)).
- Сервисы публикуют события и не зависят от уведомлений ([ADR-007](adr/ADR-007-domain-events.md)).

## `event`

Доменные события и их единственный слушатель ([ADR-007](adr/ADR-007-domain-events.md)).

| Класс | Что делает |
|---|---|
| `StudentEnrolledEvent` | Студент записан на курс (публикует `EnrollmentService`) |
| `AssignmentCreatedEvent` | Добавлено задание (публикует `AssignmentService`) |
| `SubmissionGradedEvent` | Решение оценено (публикует `SubmissionService`) |
| `QuizPassedEvent` | Студент набрал проходной балл (публикует `QuizAttemptService`) |
| `CertificateIssuedEvent` | Выдан сертификат (публикует `ProgressService`) |
| `NotificationListener` | Пять методов `@EventListener` + `@Transactional`; единственное место, где создаются `Notification`; `AssignmentCreatedEvent` рассылается всем студентам курса одним `saveAll` |

- Обработчики синхронные и работают в транзакции издателя: откат бизнес-операции откатывает и уведомление
  (ADR-007). Варианты `AFTER_COMMIT` и e-mail отклонены.
- В событиях только идентификаторы (и название курса там, где оно нужно для текста); остальное слушатель
  читает из той же транзакции.

## `web`

REST-контроллеры. Контроллер только принимает запрос, валидирует (`@Valid`, `@Validated`), вызывает интерфейс
сервиса и отдаёт DTO; бизнес-правил в нём нет ([ADR-011](adr/ADR-011-architecture.md)). Роль проверяется
`@PreAuthorize`, ресурсные правила проверяются в сервисе через `AccessPolicy`. Каждый метод описан в Swagger
(`@Operation`, `@ApiResponse` с кодами ошибок). Коды ошибок возвращает сервис (раздел выше) и
`GlobalExceptionHandler`; контроллеры собственных кодов не вводят.

Контроллер на ресурс, имена совпадают со строками таблицы API в README (`CourseController`, `EnrollmentController` и т. д.). `AssignmentController` принимает ещё решения задания, `QuizController` вопросы теста, `ModuleController` уроки модуля. Пути и права: [README, раздел «API»](../README.md#api).

`PageRequests` разбирает `sort=поле,направление` по белому списку полей и добавляет `id` вторым ключом, чтобы порядок был стабильным; неверное поле или направление дают 400 `BAD_PARAMETER`.

- Публичные GET-пути перечислены в `SecurityConfig` (каталог курсов, курс, отзывы, урок, категории, теги);
  остальные пути требуют токена. Если у метода нет `@PreAuthorize`, проверку выполняет сервис (например,
  «сам пользователь или администратор»).

## `seed`

Идемпотентное наполнение пустой базы демо-данными ([ADR-008](adr/ADR-008-config-schema-seeds.md)).

| Класс | Что делает |
|---|---|
| `DemoDataSeeder` | `ApplicationRunner` под `@ConditionalOnProperty(app.seed.enabled=true)`. Пропускает запуск, если в базе уже есть хотя бы один пользователь или не задан `app.seed.password`; все три шага идут в одной транзакции (сбой оставляет базу пустой) |
| `DemoUsers` | Шаг 1: администратор, два преподавателя, четыре студента, профили с контактами. Первого администратора создаёт прямым вызовом `UserService.create` (создавать некому) |
| `DemoCatalog` | Шаг 2: категории и теги (от имени администратора), курс «Основы Hibernate» со структурой, заданиями и тестом, ещё два курса для фильтров (от имени преподавателя) |
| `DemoQuizzes` | Тесты модулей: параметры и по три вопроса (одиночный и множественный выбор) через `QuizService` и `QuestionService` |
| `DemoLearning` | Шаг 3: записи, решения (одно оценивается), попытки тестов, завершение курса с сертификатом, отзывы |
| `SeedSecurity` | `runAs(пользователь, действие)`: кладёт в контекст безопасности синтетический `JwtAuthenticationToken` с теми же `sub` и `roles`, что у токена из `JwtService`, чтобы сервисы видели id и роль без HTTP-запроса |
| `DemoAccounts`, `DemoCourses` | Записи-носители результатов шагов (созданные пользователи; идентификаторы курсов, уроков, заданий и теста) |

- Сидер идёт через сервисы, а не `data.sql`: хэши паролей, `@MapsId` и каскады проще создавать сервисами, а
  срабатывают те же события и бизнес-проверки, что для API (ADR-008).
- Пароль демо-пользователей берётся из `SEED_PASSWORD`, в коде значения по умолчанию нет; в профиле `dev` сидер
  включён по умолчанию, в `prod` выключен.
