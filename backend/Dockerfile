
FROM maven:3.9.16-eclipse-temurin-26 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:26-jre
WORKDIR /app

LABEL org.opencontainers.image.source=https://github.com/Softwareudvikling-gruppe-6/mandatory_db

RUN groupadd --system appgroup && \
    useradd --system --gid appgroup appuser

COPY --from=build /app/target/mandatory-db-0.0.1-SNAPSHOT.jar app.jar
COPY src/main/resources/db/fixtures /flyway/fixtures
RUN chown -R appuser:appgroup /flyway/fixtures

USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
