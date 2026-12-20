# ADR-001: Стек и версии

## Задание
Java 17+, Spring Boot со Spring Data JPA, Hibernate, PostgreSQL, сборка Maven или Gradle.
Лекции курса построены на Boot 3, Hibernate 6 и `jakarta.persistence`.

## Решение
| Что | Версия | Комментарий |
|---|---|---|
| Spring Boot | 3.5.16 | линия 3.5 |
| Hibernate ORM | 6.6.53.Final | из BOM Boot |
| Java | сборка `release 17` | запускается на JDK 17 и новее |
| PostgreSQL | 17 (`postgres:17-alpine`) | |
| Testcontainers | 1.21.4 | из BOM Boot |
| springdoc-openapi | 2.8.17 | линия 2.8 рассчитана на Boot 3.5, 3.x на Boot 4 |
| MapStruct | 1.6.3 + `lombok-mapstruct-binding` 0.2.0 | |
| Spotless | 3.10.4 + google-java-format 1.28.0 | |
| JaCoCo | 0.8.16 | Boot его версией не управляет, она задана в `pom.xml` |
| Lombok, Spring Security | из BOM Boot | |
| Сборка | Maven, один модуль | монолит собирается в один артефакт |

## Отклонённые варианты
| Вариант | Почему нет |
|---|---|
| Boot 4.x и Hibernate 7 | лекции и итоговый тест на Hibernate 6; springdoc 3.x и Testcontainers 2.x меняют API без выгоды для проекта |
| Gradle | для одного модуля Gradle ничего не добавляет к Maven |
| Java 21 как target | не запустится на JDK 17, а возможности 21 проекту не нужны |
