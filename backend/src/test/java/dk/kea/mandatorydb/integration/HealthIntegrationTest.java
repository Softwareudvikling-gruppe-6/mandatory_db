package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.repository.DatabaseHealthRepository;
import dk.kea.mandatorydb.service.HealthService;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT
)
@ActiveProfiles({"demo-auth", "mysql"})
@EnabledIfEnvironmentVariable(
        named = "RUN_DB_INTEGRATION_TESTS",
        matches = "true"
)
class HealthIntegrationTest {

    @LocalServerPort
    int port;

    @Autowired
    HealthService service;

    @Autowired
    HealthRepository repository;

    @Test
    void databaseConnectionIsHealthy() {
        assertThat(repository.checkDatabase()).isEqualTo(1);
    }

    @Test
    void healthServiceReturnsHealthyStatus() {
        var response = service.health();

        assertThat(response.status()).isEqualTo("ok");
        assertThat(response.db()).isEqualTo(1);
    }

    @Test
    void healthEndpointReturnsSuccessfulResponse() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            var request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://localhost:" + port + "/health"
                    ))
                    .GET()
                    .build();

            var response = client.send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            assertThat(response.statusCode()).isEqualTo(200);
            assertThat(response.body())
                    .contains("\"status\":\"ok\"")
                    .contains("\"db\":1");
        }
    }
}
