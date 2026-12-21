# Learning Platform: учебная платформа на JPA и Hibernate

[![CI](https://github.com/soul0nsky/learning-platform/actions/workflows/ci.yml/badge.svg)](https://github.com/soul0nsky/learning-platform/actions/workflows/ci.yml)

Бэкенд онлайн-платформы: курсы, модули и уроки, задания и решения, тесты с вопросами и вариантами ответов,
запись на курс с прогрессом и сертификатом, отзывы, уведомления и аналитика. REST API с JWT, PostgreSQL,
интеграционные тесты на Testcontainers.

| | |
|---|---|
| Стек | Java 17, Spring Boot 3.5, Spring Data JPA, Hibernate 6.6, PostgreSQL 17, Spring Security (JWT HS256), MapStruct, springdoc-openapi |
| Сборка | Maven, Spotless (google-java-format), JaCoCo (порог 90 % строк и 75 % ветвлений, сборка падает ниже) |
| Тесты | 369: 52 unit-теста без Spring и базы, 317 интеграционных на PostgreSQL в Testcontainers; покрытие строк 96,4 % |
| Запуск | `docker compose up --build`: база, приложение и демо-данные одной командой |

## Быстрый старт

Нужны git, Docker и openssl. Docker Desktop для macOS и Windows или Docker Engine с плагином Compose для Linux:
<https://docs.docker.com/get-docker/>. Перед запуском Docker должен работать (на macOS и Windows значок кита
в строке меню). git и openssl на macOS и Linux обычно уже стоят; на Windows команды выполняются в Git Bash,
он ставится вместе с <https://git-scm.com/download/win>.

```bash
git clone https://github.com/soul0nsky/learning-platform.git && cd learning-platform
cp .env.example .env            # демо-значения; для своего стенда поменяйте пароли
echo "JWT_SECRET=$(openssl rand -base64 48)" >> .env   # свой ключ подписи токенов
docker compose up --build       # первая сборка 2-3 минуты
```

Без openssl ключом подойдёт любая случайная строка длиной от 64 символов: впишите её в `.env` после `JWT_SECRET=`.

| Что | Адрес |
|---|---|
| Здоровье | <http://localhost:8080/actuator/health>, ответ `{"status":"UP"}` |
| Swagger UI | <http://localhost:8080/swagger-ui.html> |
| Курсы (без токена) | <http://localhost:8080/api/courses> |

Порты заняты (например, локальным PostgreSQL на 5432): задайте другие в `.env`, `APP_PORT=8081`, `DB_PORT=5433`.

Остановка: `docker compose down`, чистая база: `docker compose down -v`. После изменения enum в коде CHECK-ограничения
старой базы не обновятся (схему создаёт `ddl-auto=update`): тоже нужен `down -v`.

## Запуск без Docker

Нужны JDK 17+, Maven 3.9+ и PostgreSQL 15+. Тестам нужен Docker: Testcontainers поднимает PostgreSQL сам.

```bash
createuser -P learning          # пароль learning, он же в .env.example
createdb -O learning learning
cp .env.example .env
echo "JWT_SECRET=$(openssl rand -base64 48)" >> .env
mvn spring-boot:run             # профиль dev по умолчанию: создаёт демо-данные
mvn verify                      # Spotless, все тесты, отчёт JaCoCo в target/site/jacoco/index.html
```

## Конфигурация

Значения берутся из переменных окружения; приложение и `docker compose` читают их из `.env`. В git лежит только
`.env.example`, паролей и ключей в коде нет.

Профили лежат в `src/main/resources`: `application.yml` (общее, `open-in-view: false`), `application-dev.yml`
(по умолчанию: демо-данные и SQL Hibernate в логе), `application-prod.yml` (`ddl-auto=validate`, без демо-данных).
В `src/test/resources/application-test.yml` включена статистика Hibernate для подсчёта запросов.

| Переменная | Пример | Зачем |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/learning` | адрес базы (в compose подставляется `db:5432`) |
| `DDL_AUTO` | `update` (dev), `validate` (prod) | режим схемы Hibernate |
| `DB_USERNAME`, `DB_PASSWORD` | `learning` | учётка приложения |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | `learning` | инициализация контейнера PostgreSQL |
| `JWT_SECRET` | 64 символа base64 | ключ подписи HS256; значения по умолчанию нет, пустой или короткий ключ останавливает старт |
| `SEED_ENABLED`, `SEED_PASSWORD` | `true` в dev, `demo12345` | демо-данные и пароль демо-учёток |
| `APP_PORT`, `DB_PORT` | `8080`, `5432` | порты на хосте для compose |
| `SPRING_PROFILES_ACTIVE` | `dev` / `prod` | профиль, по умолчанию `dev` |

## Демо-данные и сценарий проверки

В профиле dev `DemoDataSeeder` наполняет пустую базу через те же сервисы, что и API: проверки и события
срабатывают, уведомления появляются сами. Повторный старт ничего не дублирует.

| Учётка (пароль `demo12345`) | Роль | Что у неё есть |
|---|---|---|
| `admin@demo.local` | ADMIN | всё |
| `teacher@demo.local` | TEACHER | курс «Основы Hibernate»: 2 модуля по 2 урока, задание в каждом уроке, тест в каждом модуле |
| `teacher2@demo.local` | TEACHER | своих курсов нет: удобно проверить 403 на чужом курсе |
| `student1@demo.local` | STUDENT | прошёл все уроки, сдал тест, решение оценено, есть сертификат |
| `student2@demo.local` | STUDENT | решение сдано после дедлайна и ждёт оценки, тест не сдан |
| `student3@demo.local`, `student4@demo.local` | STUDENT | записаны на курсы |

Ещё 3 категории, 5 тегов, 3 курса и 2 отзыва.

### Сценарий: от регистрации до аналитики

Нужны `bash` и `curl`.

```bash
BASE=http://localhost:8080; J='Content-Type: application/json'
login() { curl -s -X POST $BASE/api/auth/login -H "$J" -d "{\"email\":\"$1\",\"password\":\"$2\"}" \
  | sed -E 's/.*"accessToken":"([^"]+)".*/\1/'; }

# 1. Регистрация студента (роль STUDENT), вход студента и преподавателя курса
ME=$(curl -s -X POST $BASE/api/auth/register -H "$J" \
  -d '{"name":"Мария Орлова","email":"maria@example.com","password":"secret123"}' | sed -E 's/^\{"id":([0-9]+).*/\1/')
S=$(login maria@example.com secret123); T=$(login teacher@demo.local demo12345)

# 2. Каталог с фильтром и структура курса, без токена
curl -s "$BASE/api/courses?tag=hibernate&size=5"
curl -s $BASE/api/courses/1                                      # модули, уроки, тест модуля

# 3. Запись на курс: 201; повтор: 409 ALREADY_ENROLLED
curl -s -X POST $BASE/api/courses/1/enrollments -H "Authorization: Bearer $S"

# 4. Задания урока и решение: 201; повтор: 409 ALREADY_SUBMITTED
curl -s $BASE/api/lessons/4/assignments -H "Authorization: Bearer $S"
SUB=$(curl -s -X POST $BASE/api/assignments/4/submissions -H "Authorization: Bearer $S" -H "$J" \
  -d '{"content":"https://github.com/maria/hibernate-hw"}' | sed -E 's/^\{"id":([0-9]+).*/\1/')

# 5. Преподаватель: решения задания и оценка: 200; оценка выше максимума: 400 SCORE_OUT_OF_RANGE
curl -s $BASE/api/assignments/4/submissions -H "Authorization: Bearer $T"
curl -s -X PATCH $BASE/api/submissions/$SUB -H "Authorization: Bearer $T" -H "$J" -d '{"score":95,"feedback":"Отлично"}'

# 6. Тест модуля: студент не видит верных ответов; попытка (вопрос и выбранные варианты): 201
curl -s $BASE/api/quizzes/1 -H "Authorization: Bearer $S"
curl -s -X POST $BASE/api/quizzes/1/submissions -H "Authorization: Bearer $S" -H "$J" \
  -d '{"answers":{"1":[1],"2":[5,6],"3":[10]}}'                 # percent 100, passed true

# 7. Результаты и уведомления студента
curl -s $BASE/api/users/$ME/submissions -H "Authorization: Bearer $S"
curl -s $BASE/api/users/me/notifications -H "Authorization: Bearer $S"   # ENROLLED, SUBMISSION_GRADED, QUIZ_PASSED

# 8. Аналитика курса и рейтинг студентов: преподаватель курса; студенту 403
curl -s $BASE/api/analytics/courses/1 -H "Authorization: Bearer $T"
curl -s "$BASE/api/analytics/courses/1/top-students?limit=5" -H "Authorization: Bearer $T"
```

То же можно пройти в Swagger UI: `POST /api/auth/login`, скопировать `accessToken`, нажать **Authorize**.
У каждой операции там есть форма, примеры и коды ответов.

## API

Префикс `/api`, формат JSON, даты в ISO-8601 UTC. Создание отвечает `201` с `Location`, `PATCH` отвечает
`200`, удаление `204`. Адрес из `Location` открывается `GET`. Постраничные списки приходят как
`{content, page, size, totalElements, totalPages}` с параметрами `page` (с 0), `size` (1..100) и `sort`; короткие
справочники (категории, теги, задания урока, рейтинг студентов) приходят массивом. Полное описание с примерами: Swagger UI, OpenAPI JSON на `/v3/api-docs`.

Служебные адреса `/actuator/health`, `/swagger-ui.html`, `/v3/api-docs` открыты всем.

Обозначения: S студент, T преподаватель, A администратор; «свой»: владелец ресурса; «преп. курса»: преподаватель этого курса.

| Ресурс | Операции | Кто |
|---|---|---|
| Аутентификация | `POST /auth/register`, `POST /auth/login` | все |
| Пользователи | `GET /users/me`; `GET, POST /users`; `GET, PATCH, DELETE /users/{id}` | вошедший; A; A или свой |
| Профиль | `GET, PUT /users/{id}/profile` | A или свой |
| Категории | `GET /categories[/{id}]`; `POST, PATCH, DELETE /categories[/{id}]` | все; A |
| Теги | `GET /tags[/{id}]`; `POST, DELETE /tags[/{id}]` | все; T, A |
| Курсы | `GET /courses?categoryId&tag&teacherId&q`, `GET /courses/{id}`; `POST /courses`; `PATCH, DELETE /courses/{id}`, `PUT /courses/{id}/tags` | все; T, A; преп. курса, A |
| Модули | `GET /modules/{id}`; `POST /courses/{id}/modules`; `PATCH, DELETE /modules/{id}` | все; преп. курса, A |
| Уроки | `GET /lessons/{id}`; `POST /modules/{id}/lessons`; `PATCH, DELETE /lessons/{id}` | все; преп. курса, A |
| Задания | `GET /lessons/{id}/assignments`, `GET /assignments/{id}`; `POST /lessons/{id}/assignments`; `PATCH, DELETE /assignments/{id}` | записанные, преп. курса, A; преп. курса, A |
| Решения | `POST /assignments/{id}/submissions`; `GET /assignments/{id}/submissions`; `PATCH /submissions/{id}` (оценка); `GET /submissions/{id}`; `GET /users/{id}/submissions` | S записанный; преп. курса; преп. курса; автор, преп. курса, A; свой, A |
| Тесты | `PUT, DELETE /modules/{id}/quiz`; `POST /quizzes/{id}/questions`; `GET, PATCH, DELETE /questions/{id}`; `GET /quizzes/{id}` | преп. курса, A; чтение и записанные (без флага `correct`) |
| Попытки тестов | `POST /quizzes/{id}/submissions`; `GET /quizzes/{id}/submissions`; `GET /users/{id}/quiz-submissions` | S записанный; преп. курса, A; свой, A |
| Записи | `POST /courses/{id}/enrollments`; `GET, DELETE /courses/{id}/enrollments/{studentId}`; `GET /courses/{id}/students`; `GET /users/{id}/courses?status` | S себя, A любого; свой, преп. курса, A; преп. курса; свой, A |
| Прогресс | `PUT /enrollments/{id}/lessons/{lessonId}/completion` (идемпотентно); `POST /enrollments/{id}/certificate`; `GET /enrollments/{id}/certificate`; `GET /users/{id}/certificates` | S владелец; преп. курса, A; владелец, преп. курса, A; свой, A |
| Отзывы | `GET /courses/{id}/reviews`, `GET /reviews/{id}`; `POST /courses/{id}/reviews`; `DELETE /reviews/{id}` | все; S записанный; автор, A |
| Уведомления | `GET /users/me/notifications?unread`; `PATCH /notifications/{id}` (`{"read":true}`) | вошедший, только свои |
| Аналитика | `GET /analytics/courses/{id}`, `GET /analytics/courses/{id}/top-students?limit`; `GET /analytics/students/{id}` | преп. курса, A; свой, A |

Примеры путей из ТЗ сделаны ресурсами, без глаголов в адресе: действие задаёт HTTP-метод.

| В ТЗ | У нас |
|---|---|
| `POST /courses/{id}/enroll?user=` | `POST /courses/{id}/enrollments`, студент берётся из токена; администратор передаёт `studentId` в теле |
| `POST /assignments/{id}/submit` | `POST /assignments/{id}/submissions` |
| `GET /users/{id}/assignments` | `GET /users/{id}/submissions` |

## Где в коде ORM-темы

Все пути относительно `src/main/java/ru/mifi/learning`. Модель и ER-диаграмма: [docs/model.md](docs/model.md).

| Тема | Где смотреть |
|---|---|
| 1-1: общий ключ `@MapsId` | `entity/Profile`; FK у владельца: `entity/CourseModule` (тест), `entity/Certificate` |
| 1-M, helper-методы, `orphanRemoval` | `entity/Course`, `entity/CourseModule`, `entity/Quiz`: `addModule`, `addLesson`, `addQuestion` |
| M-M через `@JoinTable` | `entity/Course` и `entity/Tag` (`course_tag`), `entity/QuizSubmission` (выбранные ответы) |
| M-M через сущность | `entity/Enrollment`, `Submission`, `CourseReview`, `LessonProgress` |
| Каскады и `@OnDelete` | `entity/Course` (по структуре курса), `Profile`, `Notification`, `LessonProgress` |
| Ленивая загрузка, `@EntityGraph`, `join fetch` | `repository/CourseRepository`, `EnrollmentRepository`; тесты `lazy/LazyLoadingIT`, `lazy/NPlusOneIT` |
| Проекции JPQL и агрегаты | `repository/AnalyticsQueries`, `select new` в репозиториях |
| Транзакции | `@Transactional` в `service/impl` |
| Оптимистичная блокировка | `@Version` в `entity/Course`, код `STALE_VERSION` |
| Ограничения БД и коды 409 | `exception/ConstraintErrorCodes`, тест `ConstraintMappingIT` |

Все связи `LAZY`. Каскад идёт только по структуре курса; данные студентов блокируют удаление ответом `409`
(таблица удалений в [docs/model.md](docs/model.md)).

### Ленивая загрузка и N+1

`open-in-view=false`, все связи `LAZY`, данные для чтения грузятся явно: `@EntityGraph`, `join fetch` или
`select new`. Приёмы, число запросов до и после и тесты, которые это проверяют (`LazyLoadingIT`, `NPlusOneIT`,
`CourseServiceIT`): [docs/lazy-loading.md](docs/lazy-loading.md).

## Архитектура

Один сервис, слои по пакетам: `web`, `service` (интерфейсы и `impl`), `repository`, `entity`. Каждый слой зависит
только от нижнего, сущности за пределы сервиса не выходят; наружу уходят `record`-DTO через MapStruct.

Контроллеры отвечают только за HTTP. Транзакции и правила доступа (`AccessPolicy`) живут в сервисах, уведомления
создаёт `NotificationListener` по доменным событиям. Пакеты: [docs/modules.md](docs/modules.md), причины решений:
[docs/adr](docs/adr/README.md).

## Ошибки

Любая ошибка приходит в одном формате:

```json
{"timestamp":"2026-11-12T07:50:17Z","status":409,"error":"ALREADY_ENROLLED",
 "message":"Студент 8 уже записан на курс 1","path":"/api/courses/1/enrollments","fieldErrors":[]}
```

| Статус | Когда | Примеры кодов |
|---|---|---|
| 400 | Bean Validation (`fieldErrors` по полям, сообщения по-русски), битый JSON, неверные параметры, значение не помещается в колонку | `VALIDATION_FAILED`, `MALFORMED_REQUEST`, `BAD_PARAMETER`, `INVALID_DATA`, `SCORE_OUT_OF_RANGE`, `INVALID_ANSWER` |
| 401 | нет токена, токен неверный, неверный пароль | `UNAUTHORIZED`, `BAD_CREDENTIALS` |
| 403 | роль не подходит или ресурс чужой | `FORBIDDEN`, `NOT_ENROLLED` |
| 404 | нет сущности или пути | `<СУЩНОСТЬ>_NOT_FOUND`, например `COURSE_NOT_FOUND` |
| 405 | метод не поддерживается для пути | `METHOD_NOT_ALLOWED` |
| 406 | клиент не принимает JSON (`Accept: application/xml`) | тела нет |
| 409 | дубль, конфликт версии, удаление с данными, попытки исчерпаны | `ALREADY_ENROLLED`, `EMAIL_TAKEN`, `STALE_VERSION`, `ATTEMPTS_EXCEEDED`, `HAS_LEARNING_DATA`, `QUIZ_LOCKED`, `ROLE_IN_USE`, `NAME_TAKEN` |
| 415 | тело не в JSON | `UNSUPPORTED_MEDIA_TYPE` |
| 422 | участник с неподходящей ролью | `NOT_A_STUDENT`, `NOT_A_TEACHER` |
| 500 | непредвиденная ошибка; подробностей в ответе нет, они в логе | `INTERNAL_ERROR` |

Дубли ловятся дважды: сервис проверяет заранее и отвечает понятным кодом, а при гонке двух запросов срабатывает
уникальное ограничение БД, и его имя переводится в тот же код.

## Тестирование, CI и CD

```bash
mvn verify          # нужен запущенный Docker
```

Результаты прогона, что покрыто и как устроены тесты: [docs/testing.md](docs/testing.md).

`.github/workflows/ci.yml` на push и pull request в `main` запускает `mvn verify` (Spotless, тесты, порог JaCoCo 90 % строк
и 75 % ветвлений), публикует отчёт JaCoCo и собранный jar, поднимает стенд через `docker compose` и проверяет `/actuator/health` и `/api/courses`.

Третий job `release` выпускает версию после каждого зелёного push в `main`. Мажор и минор задаются в `pom.xml`
(`1.0-SNAPSHOT`), патч растёт сам: job находит последний тег `v1.0.N`, собирает `learning-platform-1.0.(N+1).jar`
и публикует его в [Releases](https://github.com/soul0nsky/learning-platform/releases) с тегом `v1.0.(N+1)`.
Готовый jar запускается как в разделе «Запуск без Docker», только вместо `mvn spring-boot:run` команда
`java -jar learning-platform-<версия>.jar` из папки с `.env`.

`Dockerfile` двухэтапный: Maven-сборка, затем JRE 17 и непривилегированный пользователь. `docker-compose.yml` поднимает
PostgreSQL с healthcheck и приложение, которое ждёт готовности базы.

## Ограничения

- Уведомления только внутри приложения (`GET /api/users/me/notifications`), e-mail не отправляется.
- Публикации курсов (черновик, опубликован) нет: каталог показывает все курсы.
- Фронтенда нет, вместо него Swagger UI.
- `timeLimitMinutes` у теста хранится и отдаётся клиенту, но сервер время попытки не проверяет.
- Аналитика курса учитывает только студентов, записанных на курс сейчас. Средний процент по тестам в статистике
  курса считается по всем попыткам, а рейтинг и успеваемость студента берут лучшую попытку.
- Схему создаёт Hibernate (`ddl-auto=update`), миграций Flyway нет ([ADR-008](docs/adr/ADR-008-config-schema-seeds.md)).

## Документация

| Документ | О чём |
|---|---|
| [docs/model.md](docs/model.md) | ER-диаграмма, сущности, связи, каскады, уникальность, отличия от модели в задании |
| [docs/lazy-loading.md](docs/lazy-loading.md) | LIE и N+1: приёмы и число запросов |
| [docs/testing.md](docs/testing.md) | отчёт о прогоне тестов |
| [docs/modules.md](docs/modules.md) | описание каждого пакета |
| [docs/adr](docs/adr/README.md) | 11 архитектурных решений |
