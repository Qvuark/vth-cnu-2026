# syntax=docker/dockerfile:1
# Збірка та запуск match-analytics-service для безкоштовного хостингу (Render).
# Контекст збірки — корінь репозиторію (Gradle multi-module).
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /app
COPY . .
# installDist збирає дистрибутив із лаунчером і повним classpath (lib/*.jar):
# тонкий runner.jar не містить залежностей Micronaut і падає з NoClassDefFoundError.
RUN chmod +x gradlew && ./gradlew :match-analytics-service:installDist -x test --no-daemon

FROM eclipse-temurin:25-jre-alpine
WORKDIR /app
COPY --from=build /app/match-analytics-service/build/install/match-analytics-service/ ./
# Вмикає application-cloud.yml (Application.main читає VTH_ENVIRONMENT)
ENV VTH_ENVIRONMENT=cloud
# Лаунчер має -Xmx128m за замовчуванням; на Render (512 МБ) піднімаємо heap до 256 МБ
ENV JAVA_OPTS="-Xmx256m"
# Micronaut слухає ${PORT} (див. application.yml), Render задає PORT автоматично; локально — 8080
EXPOSE 8080
ENTRYPOINT ["sh", "./bin/match-analytics-service"]
