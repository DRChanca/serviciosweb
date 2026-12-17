# syntax=docker/dockerfile:1
# Dockerfile comun de los servicios Spring Boot. El contexto de build es la carpeta del servicio
# (clinica, Garaje, logs, api-gateway o mcp); docker-compose.yml lo indica en cada "build".

FROM eclipse-temurin:27-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar -x test \
    && cp build/libs/*.jar /app/app.jar

FROM eclipse-temurin:27-jre
WORKDIR /app
RUN useradd --system --no-create-home spring
COPY --from=build /app/app.jar app.jar
USER spring
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
