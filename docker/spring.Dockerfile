# syntax=docker/dockerfile:1

FROM eclipse-temurin:27-jdk AS build
WORKDIR /app
COPY gradlew settings.gradle build.gradle ./
COPY gradle gradle
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon dependencies > /dev/null
COPY src src
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon bootJar -x test \
    && cp build/libs/*.jar /app/app.jar

FROM eclipse-temurin:27-jre-alpine
WORKDIR /app
RUN adduser -S -H spring
COPY --from=build /app/app.jar app.jar
USER spring
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
