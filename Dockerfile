# syntax=docker/dockerfile:1

# ---- сборка ----
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

# Зависимости отдельным слоем: пересобирается только при изменении pom.xml
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline

COPY src ./src
# Тесты в образе не запускаются, потому что Testcontainers нужен Docker; их выполняет CI
RUN mvn -B -ntp -DskipTests package

# ---- рантайм ----
FROM eclipse-temurin:17-jre-noble
WORKDIR /app

RUN groupadd --system app && useradd --system --gid app --no-create-home app
COPY --from=build --chown=app:app /workspace/target/*.jar app.jar
USER app

EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=40s --retries=5 \
  CMD curl -fs http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "app.jar"]
