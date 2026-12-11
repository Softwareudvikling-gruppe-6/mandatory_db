FROM maven:3.9.16-eclipse-temurin-26 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package

FROM eclipse-temurin:26-jre
WORKDIR /app
COPY --from=build /app/target/migrator.jar .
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
USER 10001:10001
ENTRYPOINT ["java", "-jar", "migrator.jar"]
