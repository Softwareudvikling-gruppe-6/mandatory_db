FROM maven:3.9.16-eclipse-temurin-26 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package

FROM eclipse-temurin:26-jre
WORKDIR /app
ADD https://truststore.pki.rds.amazonaws.com/global/global-bundle.pem /tmp/global-bundle.pem
RUN set -eu; \
    awk '/-----BEGIN CERTIFICATE-----/ { n++; file = sprintf("/tmp/rds-%d.pem", n) } n > 0 { print > file }' /tmp/global-bundle.pem; \
    for cert in /tmp/rds-*.pem; do \
      alias="amazon-$(basename "$cert" .pem)"; \
      if ! keytool -importcert -noprompt -trustcacerts -alias "$alias" -cacerts -storepass changeit -file "$cert" > "/tmp/$alias.log" 2>&1; then \
        cat "/tmp/$alias.log"; \
        if ! grep -q "already exists" "/tmp/$alias.log"; then exit 1; fi; \
      fi; \
    done; \
    rm -f /tmp/global-bundle.pem /tmp/rds-*.pem /tmp/amazon-*.log
COPY --from=build /app/target/migrator.jar .
USER 10001:10001
ENTRYPOINT ["java", "-jar", "migrator.jar"]
