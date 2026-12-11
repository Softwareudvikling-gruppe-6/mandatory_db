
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

RUN apt-get update && apt-get install -y --no-install-recommends curl \
  && curl -fsSL --proto '=https' --proto-redir '=https' https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem -o /tmp/global-bundle.pem \
  && csplit -s -z -f /tmp/rds- -b '%03d.pem' /tmp/global-bundle.pem '/-----BEGIN CERTIFICATE-----/' '{*}' \
  && for cert in /tmp/rds-*.pem; do \
       keytool -importcert -noprompt -trustcacerts \
         -alias "amazon-rds-$(basename "$cert" .pem)" \
         -file "$cert" \
         -cacerts \
         -storepass changeit; \
     done \
  && rm -f /tmp/global-bundle.pem /tmp/rds-*.pem \
  && apt-get purge -y --auto-remove curl \
  && rm -rf /var/lib/apt/lists/*

USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
