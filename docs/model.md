# Модель данных

Учебная платформа: 18 сущностей JPA (пакет `ru.mifi.learning.entity`) и две таблицы связи без сущности:
`course_tag` и `quiz_submission_answers`. Схему создаёт Hibernate (`ddl-auto`, см. [ADR-008](adr/ADR-008-config-schema-seeds.md)),
поэтому имена таблиц и ограничений ниже взяты из аннотаций.

Общие правила, которые не повторяются в таблицах:

- Предки: `@MappedSuperclass Auditable` (`created_at`, `updated_at` через `@CreationTimestamp` / `@UpdateTimestamp`,
  `equals`/`hashCode` по `id` с учётом прокси) и `@MappedSuperclass BaseEntity extends Auditable` (`id`, `IDENTITY`).
  `Profile` наследует `Auditable` без `BaseEntity`, потому что его ключ задаёт `@MapsId`.
- Все `@ManyToOne` и `@OneToOne` объявлены `fetch = LAZY`, EAGER нет ([ADR-004](adr/ADR-004-lazy-loading.md),
  [lazy-loading.md](lazy-loading.md)).
- Перечисления хранятся строкой (`@Enumerated(STRING)`), колонка длиной 32.
- `@Embeddable ContactInfo` (`phone`, `telegram`, `city`) встроен в `Profile`; в счёт сущностей не входит.

## ER-диаграмма

Показаны ключи и столбцы, участвующие в связях и ограничениях.

```mermaid
erDiagram
  User {
    bigint id PK
    varchar email UK "uk_users_email"
    varchar role "STUDENT, TEACHER, ADMIN"
  }
  Profile {
    bigint user_id PK, FK "= users.id (MapsId)"
    varchar phone "ContactInfo"
  }
  Category {
    bigint id PK
    varchar name UK "uk_categories_name"
  }
  Tag {
    bigint id PK
    varchar name UK "uk_tags_name"
  }
  Course {
    bigint id PK
    bigint category_id FK
    bigint teacher_id FK
    bigint version "Version"
  }
  course_tag {
    bigint course_id PK, FK
    bigint tag_id PK, FK
  }
  Enrollment {
    bigint id PK
    bigint user_id FK
    bigint course_id FK
    varchar status "ACTIVE, COMPLETED"
  }
  Certificate {
    bigint id PK
    bigint enrollment_id FK, UK
    uuid code UK "uk_certificates_code"
  }
  CourseModule {
    bigint id PK
    bigint course_id FK
    bigint quiz_id FK, UK "nullable"
  }
  Lesson {
    bigint id PK
    bigint module_id FK
  }
  LessonProgress {
    bigint id PK
    bigint enrollment_id FK "ON DELETE CASCADE"
    bigint lesson_id FK
  }
  Assignment {
    bigint id PK
    bigint lesson_id FK
  }
  Submission {
    bigint id PK
    bigint assignment_id FK
    bigint student_id FK
  }
  Quiz {
    bigint id PK
  }
  Question {
    bigint id PK
    bigint quiz_id FK
  }
  AnswerOption {
    bigint id PK
    bigint question_id FK
  }
  QuizSubmission {
    bigint id PK
    bigint quiz_id FK
    bigint student_id FK
    int attempt_no
  }
  quiz_submission_answers {
    bigint quiz_submission_id PK, FK
    bigint answer_option_id PK, FK
  }
  CourseReview {
    bigint id PK
    bigint course_id FK
    bigint student_id FK
  }
  Notification {
    bigint id PK
    bigint user_id FK "ON DELETE CASCADE"
  }

  User ||--o| Profile : "1-1, MapsId"
  User ||--o{ Course : "teacher"
  Category ||--o{ Course : "category"
  Course ||--o{ course_tag : "M-M"
  Tag ||--o{ course_tag : "M-M"
  User ||--o{ Enrollment : "student"
  Course ||--o{ Enrollment : "course"
  Enrollment ||--o| Certificate : "1-1"
  Enrollment ||--o{ LessonProgress : "progress"
  Lesson ||--o{ LessonProgress : "lesson"
  Course ||--o{ CourseModule : "modules"
  CourseModule ||--o{ Lesson : "lessons"
  CourseModule |o--o| Quiz : "1-1, modules.quiz_id"
  Lesson ||--o{ Assignment : "assignments"
  Assignment ||--o{ Submission : "submissions"
  User ||--o{ Submission : "student"
  Quiz ||--o{ Question : "questions"
  Question ||--o{ AnswerOption : "options"
  Quiz ||--o{ QuizSubmission : "attempts"
  User ||--o{ QuizSubmission : "student"
  QuizSubmission ||--o{ quiz_submission_answers : "M-M"
  AnswerOption ||--o{ quiz_submission_answers : "M-M"
  Course ||--o{ CourseReview : "reviews"
  User ||--o{ CourseReview : "student"
  User ||--o{ Notification : "recipient"
```

## Сущности

| Сущность | Таблица | Связи |
|---|---|---|
| `User` | `users` | роль хранится полем `role`; ведёт курсы (1-M `Course`), записи, решения, попытки тестов, отзывы; профиль ссылается на него через `@MapsId`, обратного поля нет |
| `Profile` | `profiles` | 1-1 с `User` (`@MapsId`, PK = `users.id`, `@OnDelete(CASCADE)`); `@Embedded ContactInfo` |
| `Category` | `categories` | 1-M `Course` |
| `Tag` | `tags` | M-M `Course` через `course_tag` (обратная сторона, `mappedBy = "tags"`) |
| `Course` | `courses` | M-1 `Category`, M-1 `User` (teacher), 1-M `CourseModule` (каскад), M-M `Tag` (владелец, `course_tag`), 1-M `Enrollment`, 1-M `CourseReview`; `@Version` |
| `Enrollment` | `enrollments` | M-1 `User` (`user_id`), M-1 `Course`; M-M между `User` и `Course` через сущность; 1-M `LessonProgress`; на него ссылается `Certificate` |
| `CourseModule` | `modules` | M-1 `Course`, 1-M `Lesson` (каскад), 1-1 `Quiz` (FK `quiz_id` в этой таблице, каскад) |
| `Lesson` | `lessons` | M-1 `CourseModule`, 1-M `Assignment` (каскад) |
| `Assignment` | `assignments` | M-1 `Lesson`, 1-M `Submission` (без каскада) |
| `Submission` | `submissions` | M-1 `Assignment`, M-1 `User` (`student_id`) |
| `Quiz` | `quizzes` | 1-M `Question` (каскад); модуль теста ищется запросом, обратного поля нет |
| `Question` | `questions` | M-1 `Quiz`, 1-M `AnswerOption` (каскад) |
| `AnswerOption` | `answer_options` | M-1 `Question`; M-M `QuizSubmission` через `quiz_submission_answers` (со стороны попытки) |
| `QuizSubmission` | `quiz_submissions` | M-1 `Quiz`, M-1 `User` (`student_id`), M-M `AnswerOption` (владелец, `quiz_submission_answers`) |
| `CourseReview` | `course_reviews` | M-1 `Course`, M-1 `User` (`student_id`) |
| `Notification` | `notifications` | M-1 `User` (`user_id`, получатель, `@OnDelete(CASCADE)`) |
| `LessonProgress` | `lesson_progress` | M-1 `Enrollment` (`@OnDelete(CASCADE)`), M-1 `Lesson` |
| `Certificate` | `certificates` | 1-1 `Enrollment` (FK `enrollment_id` в этой таблице) |

Таблицы без сущности: `course_tag` (`course_id`, `tag_id`) и `quiz_submission_answers`
(`quiz_submission_id`, `answer_option_id`).

## Виды связей

### Один к одному

Все три связи 1-1 реализованы по-разному, но владелец всегда тот, у кого внешний ключ
([ADR-003](adr/ADR-003-one-to-one.md)): обратная сторона 1-1 не бывает ленивой без bytecode enhancement.

**1. Общий первичный ключ (`@MapsId`): `User` и `Profile`.** Ключ профиля совпадает с ключом пользователя;
`user_id` служит и PK, и FK. В `User` поля `profile` нет, профиль читают по `findById(userId)`.

```java
// Profile
@Id private Long id;

@MapsId
@OneToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "user_id")
@OnDelete(action = OnDeleteAction.CASCADE)
private User user;
```

**2. Внешний ключ у владельца: `CourseModule` и `Quiz`.** Колонка `modules.quiz_id` (nullable, уникальна);
тест может отсутствовать. Каскад ORM идёт от модуля к тесту, вопросам и вариантам; в `Quiz` обратного поля нет.

```java
// CourseModule
@OneToOne(fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
@JoinColumn(name = "quiz_id")
private Quiz quiz;
```

**3. Внешний ключ у зависимой сущности: `Certificate` ссылается на `Enrollment`.** Колонка
`certificates.enrollment_id` (`NOT NULL`, уникальна): сертификат появляется позже записи, в `Enrollment` поля нет.

```java
// Certificate
@OneToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "enrollment_id", nullable = false)
private Enrollment enrollment;
```

### Один ко многим

Сторона «многие» объявлена как `@ManyToOne(fetch = LAZY, optional = ...)` с FK, сторона «один» как `@OneToMany(mappedBy)` там,
где коллекция нужна в домене. Примеры (владелец коллекции, затем элементы): `Category` и `Course`, `User` (teacher) и `Course`, `Course` и `CourseModule`,
`CourseModule` и `Lesson`, `Lesson` и `Assignment`, `Assignment` и `Submission`, `Quiz` и `Question`,
`Question` и `AnswerOption`, `Course` и `CourseReview`, `User` и `Notification`, `Enrollment` и `LessonProgress`.

```java
// Course (сторона «один», композиция с каскадом)
@OneToMany(mappedBy = "course", fetch = FetchType.LAZY, cascade = CascadeType.ALL, orphanRemoval = true)
@OrderBy("orderIndex ASC, id ASC")
private List<CourseModule> modules = new ArrayList<>();

// CourseModule (сторона «многие», владелец связи)
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "course_id", nullable = false)
private Course course;
```

Для композиций в сущностях есть helper-методы, которые меняют обе стороны связи сразу:
`Course.addModule/removeModule`, `CourseModule.addLesson/removeLesson`, `Lesson.addAssignment/removeAssignment`,
`Quiz.addQuestion/removeQuestion`, `Question.addOption/removeOption`.

### Многие ко многим

**Через `@JoinTable`, без сущности: `Course` и `Tag` (`course_tag`).** Владелец `Course`, в `Tag` обратная
сторона `mappedBy`. Каскада `REMOVE` нет. Так же устроена связь `QuizSubmission` и `AnswerOption`
(`quiz_submission_answers`: какие варианты студент выбрал в попытке).

```java
// Course
@ManyToMany(fetch = FetchType.LAZY)
@JoinTable(
    name = "course_tag",
    joinColumns = @JoinColumn(name = "course_id"),
    inverseJoinColumns = @JoinColumn(name = "tag_id"))
private Set<Tag> tags = new HashSet<>();

// Tag
@ManyToMany(mappedBy = "tags")
private Set<Course> courses = new HashSet<>();
```

**Через сущность: `User` и `Course` (`Enrollment`).** У связи есть собственные данные (дата записи, статус,
дата завершения), поэтому связка становится полноценной сущностью с двумя `@ManyToOne` и `UNIQUE` на пару.
Тот же приём у пар `User` и `Assignment` (`Submission`), `User` и `Quiz` (`QuizSubmission`),
`User` и `Course` (`CourseReview`), `Enrollment` и `Lesson` (`LessonProgress`).

```java
// Enrollment
@Table(name = "enrollments",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_enrollment_student_course", columnNames = {"user_id", "course_id"}))

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "user_id", nullable = false)
private User student;

@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "course_id", nullable = false)
private Course course;
```

## Каскады и удаление

Принципы описаны в [ADR-005](adr/ADR-005-delete-policy.md). Каскад ORM (`ALL` + `orphanRemoval`) идёт только по композиции
структуры курса; данные студентов не удаляются каскадом никогда.

**Каскадится по структуре (ORM):**

- `Course`, `CourseModule`, `Lesson`, `Assignment` (вложенность сверху вниз);
- `CourseModule`, `Quiz`, `Question`, `AnswerOption`;
- строки `course_tag` при удалении курса (владелец связи `Course`), без `CascadeType.REMOVE`.

**Каскадится в БД (`@OnDelete(CASCADE)`):**

| Зависимая сущность | Владелец | Зачем |
|---|---|---|
| `Profile` | `User` | профиль не живёт без пользователя |
| `Notification` | `User` | уведомления удаляются вместе с получателем |
| `LessonProgress` | `Enrollment` | отписка удаляет прогресс одним `DELETE` в базе; в `Enrollment.progress` каскада ORM нет |

**Даёт 409 (проверка в сервисе; внешние ключи БД страхуют от гонки):**

| Удаляем | Условие | Код |
|---|---|---|
| `Course` | есть записи, решения, попытки тестов или отзывы | `COURSE_HAS_LEARNING_DATA` |
| `CourseModule`, `Lesson` | есть решения, попытки тестов или прогресс по их урокам | `HAS_LEARNING_DATA` |
| `Assignment` | есть решения студентов | `HAS_LEARNING_DATA` |
| `Question`, `AnswerOption` (изменение и удаление), `Quiz` (удаление; смена порога, лимита попыток или времени) | по тесту есть попытки | `QUIZ_LOCKED` |
| `User` (смена роли администратором) | у преподавателя есть курсы; у студента записи, решения или попытки | `ROLE_IN_USE` |
| `Category` | в ней есть курсы | `CATEGORY_IN_USE` |
| `User` | ведёт курсы либо есть записи, решения, попытки, отзывы | `USER_HAS_DATA` |
| `Enrollment` (отписка) | статус `COMPLETED` (выдан сертификат) | `ENROLLMENT_COMPLETED` |

**Удаляется без ограничений:** курс только со структурой (весь каскад выше); `Tag`: сервис сначала снимает его
со всех курсов (`delete from course_tag where tag_id = ...`, так как `Tag` обратная сторона связи), затем удаляет;
`User` без данных удаляется вместе с профилем и уведомлениями (БД), `Enrollment` в статусе `ACTIVE` вместе с прогрессом (БД).

## Уникальность

Все `UNIQUE` заданы через `@UniqueConstraint(name = ...)`. С `@Column(unique = true)` PostgreSQL сам
назвал бы ограничение (`users_email_key`), и преобразование нарушения в код ошибки по имени стало бы хрупким.
Соответствие имени коду задаёт `exception/ConstraintErrorCodes.java`; нарушение приходит как HTTP 409
(`DataIntegrityViolationException` обрабатывает `GlobalExceptionHandler`), неизвестное имя даёт `CONSTRAINT_VIOLATION`.

| Ограничение | Таблица (колонки) | Код ошибки 409 |
|---|---|---|
| `uk_users_email` | `users` (`email`) | `EMAIL_TAKEN` |
| `uk_categories_name` | `categories` (`name`) | `NAME_TAKEN` |
| `uk_tags_name` | `tags` (`name`) | `NAME_TAKEN` |
| `uk_enrollment_student_course` | `enrollments` (`user_id`, `course_id`) | `ALREADY_ENROLLED` |
| `uk_submission_assignment_student` | `submissions` (`assignment_id`, `student_id`) | `ALREADY_SUBMITTED` |
| `uk_quiz_submission_attempt` | `quiz_submissions` (`quiz_id`, `student_id`, `attempt_no`) | `ATTEMPT_CONFLICT` |
| `uk_course_review_student_course` | `course_reviews` (`course_id`, `student_id`) | `ALREADY_REVIEWED` |
| `uk_lesson_progress_enrollment_lesson` | `lesson_progress` (`enrollment_id`, `lesson_id`) | `CONSTRAINT_VIOLATION`; повторная отметка урока не ошибка: сервис проверяет заранее и возвращает 200 |
| `uk_certificates_code` | `certificates` (`code`) | `CONSTRAINT_VIOLATION` |
| без имени (создаёт Hibernate) | `modules` (`quiz_id`) | `CONSTRAINT_VIOLATION`; дубль отсекает сервис |
| без имени (создаёт Hibernate) | `certificates` (`enrollment_id`) | `CONSTRAINT_VIOLATION`; повторное завершение записи сервис отклоняет кодом `ALREADY_COMPLETED` |

Для колонки FK любого `@OneToOne` Hibernate 6.6 сам создаёт `UNIQUE` и молча отбрасывает одноимённый
`@UniqueConstraint`; имя получается разным в режимах `create` (`<таблица>_<колонка>_key`) и `update`
(`uk<хеш>`). Поэтому две уникальности 1-1 по имени не маппятся, а коды дублей дают проверки в сервисах.

Hibernate 6.6 также генерирует `CHECK` для `@Enumerated(STRING)` (`users_role_check ... IN (...)`).
Новое значение перечисления при `ddl-auto=update` такое ограничение не обновит, поэтому в dev нужно пересоздать схему
(`docker compose down -v`).

## Отличия от модели в задании

Задание описывает сущности, поля и связи текстом и ER-диаграммой. Проект отходит от них в пяти местах.

| В задании | В проекте | Почему |
|---|---|---|
| `User.profile` как `@OneToOne(mappedBy, LAZY)` | обратного поля нет, `Profile` через `@MapsId` | обратная сторона 1-1 не бывает ленивой без bytecode enhancement: 2 запроса на каждого `User` вместо 1 |
| `Quiz.module_id`, `Module.quiz` через `mappedBy` | FK `modules.quiz_id` | та же причина; владелец-модуль даёт ленивую связь и каскад ORM от модуля к тесту |
| класс `Module` | `CourseModule` | `java.lang.Module` импортирован неявно во всех классах |
| 15 сущностей | 18 (+ `Notification`, `LessonProgress`, `Certificate`) | уведомления, прогресс по урокам и сертификат нужны для функций платформы |
| `answers: Map<QuestionId, SelectedOptionId>` | `Map<Long, Set<Long>>` | вопросы с несколькими верными ответами (`MULTIPLE_CHOICE`) |
