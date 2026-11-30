package dk.kea.mandatorydb.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo-auth")
@EnabledIfEnvironmentVariable(named = "RUN_DB_INTEGRATION_TESTS", matches = "true")
@EnabledIfEnvironmentVariable(named = "OPENROUTER_API_KEY", matches = ".+")
class GenerateDocumentsTest {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    private final String login = "login-" + UUID.randomUUID().toString().substring(0, 12);
    private Integer movieId;

    @AfterEach
    void cleanup() {
        if (movieId != null) {
            jdbc.update("DELETE FROM Movie WHERE movie_id = ?", movieId);
        }
    }

    @Test
    void postingGenerateStoresOneOfEachDocumentAndTheLinks() throws Exception {
        var http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var csrf = new ObjectMapper().readTree(send(http, "GET", "/api/auth/csrf", null, null, null, null).body());
        String header = csrf.get("headerName").asText();
        String token = csrf.get("token").asText();
        assertThat(send(http, "POST", "/api/auth/register", "application/json",
                "{\"username\":\"" + login + "\",\"email\":\"" + login + "@example.test\",\"password\":\"secret\"}",
                header, token).statusCode()).isEqualTo(201);
        assertThat(send(http, "POST", "/api/auth/login", "application/json",
                "{\"email\":\"" + login + "@example.test\",\"password\":\"secret\"}",
                header, token).statusCode()).isEqualTo(200);
        Integer before = jdbc.queryForObject("SELECT COALESCE(MAX(movie_id), 0) FROM Movie", Integer.class);
        assertThat(send(http, "POST", "/generate", null, null, header, token).statusCode()).isEqualTo(200);
        movieId = jdbc.queryForObject("SELECT MAX(movie_id) FROM Movie", Integer.class);
        assertThat(movieId).isGreaterThan(before);
        Integer userId = jdbc.queryForObject("""
                SELECT w.user_id FROM Watchlist w
                JOIN WatchlistMovie wm ON wm.watchlist_id = w.watchlist_id
                WHERE wm.movie_id = ?
                """, Integer.class, movieId);
        Integer personId = jdbc.queryForObject(
                "SELECT person_id FROM MoviePerson WHERE movie_id = ?", Integer.class, movieId);
        Integer awardId = jdbc.queryForObject(
                "SELECT award_id FROM AwardNomination WHERE movie_id = ? AND person_id = ?",
                Integer.class, movieId, personId);
        assertThat(count("""
                SELECT COUNT(*) FROM Watchlist w
                JOIN WatchlistMovie wm ON wm.watchlist_id = w.watchlist_id
                WHERE w.user_id = ? AND wm.movie_id = ?
                """, userId, movieId)).isEqualTo(1);
        assertThat(count("""
                SELECT COUNT(*) FROM AwardNomination
                WHERE award_id = ? AND movie_id = ? AND person_id = ?
                """, awardId, movieId, personId)).isEqualTo(1);
        assertThat(count("""
                SELECT COUNT(*) FROM MoviePerson WHERE movie_id = ? AND person_id = ?
                """, movieId, personId)).isEqualTo(1);
    }

    private Integer count(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    private HttpResponse<String> send(HttpClient http, String method, String path, String type, String body,
                                      String csrfHeader, String csrfToken) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        if (csrfHeader != null) {
            request.header(csrfHeader, csrfToken);
        }
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", type).method(method, HttpRequest.BodyPublishers.ofString(body));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
