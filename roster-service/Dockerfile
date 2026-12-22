# syntax=docker/dockerfile:1
# Збірка та запуск roster-service для безкоштовного хостингу (Render).
# Контекст збірки — корінь репозиторію (Gradle multi-module).
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /app
COPY . .
RUN chmod +x gradlew && ./gradlew :roster-service:build -x test --no-daemon

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /app/roster-service/build/libs/roster-service-1.0.0-runner.jar app.jar
# Вмикає application-cloud.yml (Application.main читає VTH_ENVIRONMENT)
ENV VTH_ENVIRONMENT=cloud
# Micronaut слухає ${PORT} (див. application.yml), Render задає PORT автоматично; локально — 8080
EXPOSE 8080
ENTRYPOINT ["java","-Xms64m","-Xmx256m","-XX:+UseSerialGC","-jar","app.jar"]
