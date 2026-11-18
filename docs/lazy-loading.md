# Ленивая загрузка и N+1

## Что это

`LazyInitializationException` (LIE) возникает, когда ленивую связь трогают после закрытия сессии: сущность прочитана
репозиторием вне транзакции, а коллекция понадобилась позже. N+1: один запрос за списком и ещё по одному на ленивую
связь каждого элемента; 5 курсов дают 6 запросов, 1000 курсов 1001.

В проекте все `@ManyToOne` и коллекции объявлены `LAZY`, а нужные данные каждый метод чтения грузит сам
(`@EntityGraph(attributePaths)` или `join fetch`). Проверяют это `LazyLoadingIT` и `NPlusOneIT` в
`src/test/java/ru/mifi/learning/lazy/`; запросы считает `SessionFactory.getStatistics().getPrepareStatementCount()`
после `clear()` (в профиле test включён `generate_statistics`).

## Приёмы и фактическое число запросов

Данные: курс с 2 модулями по 2 урока; для списка - 5 курсов у 5 разных преподавателей.

| Приём | Где в коде | Запросов до | Запросов после | Тест |
|---|---|---|---|---|
| Ленивая коллекция вне транзакции (ошибка) | `CourseRepository#findById`, затем `course.getModules()` | - | 1 запрос курса, затем LIE | `lazyCollection_outsideTransaction_throwsLazyInitializationException` |
| `@EntityGraph` | `CourseRepository#findWithModulesById` | LIE | 1 | `entityGraph_loadsModulesInOneQuery` |
| `join fetch` | JPQL `select c from Course c left join fetch c.modules where c.id = :id` (в самом тесте через `EntityManager`) | LIE | 1 | `joinFetch_loadsModulesInOneQuery` |
| DTO внутри транзакции | `CourseServiceImpl#getDetails` (`findDetailsById`, `findAllWithTagsByIdIn`, `LessonRepository#findByModuleIdInOrderByOrderIndexAscIdAsc`) | LIE | 3 (курс с модулями, теги, уроки) | `dtoInsideTransaction_noLazyException` |
| `Hibernate.initialize` | `CourseRepository#findById` + `Hibernate.initialize(course.getModules())` внутри транзакции | LIE | 2 (курс, модули) | `hibernateInitialize_insideTransaction_thenAccessibleOutside` |
| Список курсов с графом | `CourseRepository#findAll(Specification, Pageable)` (граф `category`, `teacher`) | 1 + 5 (см. ниже) | 2 (выборка + count) | `courseList_usesSelectAndCountQueries` |
| Голый `findAll()` (так делать нельзя) | `CourseRepository#findAll()` + `getTeacher().getEmail()` | - | 1 + 5 = 6 | `naiveFindAll_causesNPlusOne` |

Замечания:

- Count страницы выполняется, только если страница заполнена целиком: при размере страницы больше числа
  курсов Spring Data его пропускает, и запрос был бы один. Тест берёт размер страницы, равный числу курсов.
- Сервисный список `CourseServiceImpl#list` добавляет к этому запрос тегов (`findAllWithTagsByIdIn`);
  его число проверяет `CourseServiceIT`.
- В одном графе или `join fetch` - не больше одной коллекции: иначе строки умножаются и элементы
  списков задваиваются. Вторую коллекцию грузят отдельным запросом.
- Пагинация с `join fetch` коллекции запрещена: Hibernate режет страницу в памяти. Для страниц граф
  строится только по связям to-one.

## Почему `open-in-view: false`

По умолчанию Spring Boot держит сессию открытой весь HTTP-запрос: LIE в контроллере не возникает, зато запросы
уходят при сериализации JSON, а соединение занято до конца ответа. В проекте `spring.jpa.open-in-view=false`, сессия
живёт только внутри транзакции сервиса, и обращение к незагруженной связи падает сразу в тесте
([ADR-004](adr/ADR-004-lazy-loading.md)).
