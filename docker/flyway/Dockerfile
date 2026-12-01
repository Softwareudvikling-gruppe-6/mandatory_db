FROM maven:3.9.16-eclipse-temurin-26 AS driver

RUN mvn -B dependency:copy \
    -Dartifact=com.mysql:mysql-connector-j:9.7.0 \
    -DoutputDirectory=/drivers

FROM flyway/flyway:12.4.0-alpine

COPY --from=driver /drivers/mysql-connector-j-9.7.0.jar /flyway/drivers/