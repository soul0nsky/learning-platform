# ADR-003: Связь 1-1, владелец там, где внешний ключ

Статус: принято.

## Контекст
Задание советует `@OneToOne(mappedBy = "user", fetch = LAZY)` в `User` и `mappedBy` в модуле. На обратной
стороне 1-1 Hibernate не знает, есть ли строка, и не может вернуть прокси, поэтому `LAZY` игнорируется: каждая
загрузка `User` делает 2 запроса. В списке курсов с `join fetch teacher` это добавляет по запросу профиля на каждого преподавателя: 1 + N вместо 1.

## Решение
| Связь | Техника | Почему |
|---|---|---|
| User и Profile | `Profile.id` равен `users.id` через `@MapsId`; в `User` поля нет; `ProfileRepository.findById(userId)` | 1 запрос; ключ профиля известен без запроса; `user_id` одновременно PK и FK |
| CourseModule и Quiz | FK `modules.quiz_id UNIQUE`, `@OneToOne(LAZY, cascade = ALL, orphanRemoval = true)` в модуле; в `Quiz` поля нет | владелец ленивый; каскад ORM идёт от модуля к тесту, вопросам и вариантам |
| Enrollment и Certificate | FK `certificates.enrollment_id UNIQUE NOT NULL`; в `Enrollment` поля нет | сертификат появляется позже записи |

User и Profile создаются одним `@Transactional` методом сервиса: `@MapsId` с отсоединённым `User` падает с
`detached entity passed to persist`.

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| `mappedBy` и LAZY, как советует задание | связь не становится ленивой |
| bytecode enhancement (`hibernate-enhance-maven-plugin`, `enableLazyInitialization`) | помогает, но меняет поведение всех сущностей и сборку; для учебного проекта непрозрачно |
| `@LazyToOne(NO_PROXY)` | устарело в Hibernate 6, требует того же enhancement |
