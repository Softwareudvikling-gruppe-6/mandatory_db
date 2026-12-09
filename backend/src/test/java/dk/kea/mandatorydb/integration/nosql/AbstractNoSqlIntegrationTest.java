package dk.kea.mandatorydb.integration.nosql;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The main API flows, tested over HTTP so the same tests run on MongoDB and on Neo4j.
 * The databases hold the data from the migrator and are not rolled back, so every test
 * uses its own user and titles. Run through docker-compose.integration.yml with the nosql profile.
 * JUnit does not inherit the switch on RUN_NOSQL_INTEGRATION_TESTS, so each subclass declares it.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class AbstractNoSqlIntegrationTest {

    /** Blade Runner in the MySQL test data. These tests only read it. */
    private static final int BLADE_RUNNER = 1;

    /**
     * Blade Runner 2049 has imported ratings. The tests that write use it and leave the movies that
     * CrossDatabaseQueryIntegrationTest compares unchanged.
     */
    private static final int BLADE_RUNNER_2049 = 2;

    @LocalServerPort
    int port;

    private final ObjectMapper mapper = new ObjectMapper();
    private final String name = "it-" + UUID.randomUUID();
    private final HttpClient client = HttpClient.newBuilder()
            .cookieHandler(new CookieManager(null, CookiePolicy.ACCEPT_ALL))
            .build();

    /** The action types of the movie's audit entries, oldest first, read directly from the database. */
    abstract List<String> auditActions(int movieId);

    /** Stores ADMIN on the named account. The next login puts that role in the JWT. */
    abstract void makeAdmin(String username);

    @AfterEach
    void closeClient() {
        client.close();
    }

    @Test
    void healthIsOk() throws Exception {
        var response = send("GET", "/health", null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("status").asText()).isEqualTo("ok");
    }

    @Test
    void importedMovieCanBeRead() throws Exception {
        var response = send("GET", "/movies/" + BLADE_RUNNER, null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("title").asText()).isEqualTo("Blade Runner");
    }

    @Test
    void registeredUserCanLogIn() throws Exception {
        registerAndLogIn();

        var me = send("GET", "/api/auth/me", null);

        assertThat(me.statusCode()).isEqualTo(200);
        assertThat(json(me).path("username").asText()).isEqualTo(name);
    }

    @Test
    void movieCanBeCreatedUpdatedAndDeletedWithAudit() throws Exception {
        registerAndLogIn();

        var created = send("POST", "/movies", movie(name + " Original"));
        assertThat(created.statusCode()).isEqualTo(201);
        int movieId = json(created).path("movieId").asInt();

        var updated = send("PUT", "/movies/" + movieId, movie(name + " Updated"));
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(json(send("GET", "/movies/" + movieId, null)).path("title").asText())
                .isEqualTo(name + " Updated");

        assertThat(send("DELETE", "/movies/" + movieId, null).statusCode()).isEqualTo(403);
        makeAdmin(name);
        assertThat(send("POST", "/api/auth/login",
                Map.of("email", name + "@example.test", "password", "IntegrationPassword123"))
                .statusCode()).isEqualTo(200);
        assertThat(send("DELETE", "/movies/" + movieId, null).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/movies/" + movieId, null).statusCode()).isEqualTo(404);

        assertThat(auditActions(movieId)).containsExactly("INSERT", "UPDATE", "DELETE");
    }

    @Test
    void ratingChangesAverageAndSecondRatingIsConflict() throws Exception {
        registerAndLogIn();
        var path = "/movies/" + BLADE_RUNNER_2049;
        var before = json(send("GET", path + "/average-rating", null));

        var rating = send("POST", path + "/ratings", Map.of("score", 1.0));
        var after = json(send("GET", path + "/average-rating", null));

        assertThat(rating.statusCode()).isEqualTo(201);
        assertThat(before.isNumber()).as("average of the imported ratings").isTrue();
        assertThat(after.asDouble()).isLessThan(before.asDouble());
        assertThat(send("POST", path + "/ratings", Map.of("score", 2.0)).statusCode()).isEqualTo(409);
    }

    @Test
    void reviewAndWatchlistWithMovieCanBeCreated() throws Exception {
        registerAndLogIn();

        var review = send("POST", "/movies/" + BLADE_RUNNER_2049 + "/reviews",
                Map.of("title", name, "reviewText", "Integration test review", "containsSpoilers", false));
        assertThat(review.statusCode()).isEqualTo(201);
        var stored = send("GET", "/reviews/" + json(review).path("reviewId").asInt(), null);
        assertThat(json(stored).path("title").asText()).isEqualTo(name);

        var watchlist = send("POST", "/watchlists", Map.of("name", name, "isPublic", false));
        assertThat(watchlist.statusCode()).isEqualTo(201);
        var watchlistPath = "/watchlists/" + json(watchlist).path("watchlistId").asInt();
        assertThat(send("PUT", watchlistPath + "/movies/" + BLADE_RUNNER_2049, null).statusCode()).isEqualTo(204);

        var movies = json(send("GET", watchlistPath, null)).path("movies");
        assertThat(movies).hasSize(1);
        assertThat(movies.get(0).path("title").asText()).isEqualTo("Blade Runner 2049");
    }

    private void registerAndLogIn() throws Exception {
        var email = name + "@example.test";
        var password = "IntegrationPassword123";
        assertThat(send("POST", "/api/auth/register",
                Map.of("username", name, "email", email, "password", password)).statusCode()).isEqualTo(201);
        assertThat(send("POST", "/api/auth/login",
                Map.of("email", email, "password", password)).statusCode()).isEqualTo(200);
    }

    private static Map<String, Object> movie(String title) {
        return Map.of("title", title, "description", "Integration test",
                "releaseDate", "2020-05-01", "runtimeMinutes", 120);
    }

    /** Sends a request with the session cookie. Requests that change data also get a fresh CSRF token. */
    private HttpResponse<String> send(String method, String path, Object body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)));
        if (!method.equals("GET")) {
            var csrf = json(send("GET", "/api/auth/csrf", null));
            request.header(csrf.path("headerName").asText(), csrf.path("token").asText());
        }
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private JsonNode json(HttpResponse<String> response) throws Exception {
        return mapper.readTree(response.body());
    }
}
