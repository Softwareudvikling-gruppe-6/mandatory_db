FROM maven:3.9.16-eclipse-temurin-26 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package

FROM eclipse-temurin:26-jre
WORKDIR /app
COPY --from=build /app/target/migrator.jar .
USER 10001:10001
ENTRYPOINT ["java", "-jar", "migrator.jar"]
