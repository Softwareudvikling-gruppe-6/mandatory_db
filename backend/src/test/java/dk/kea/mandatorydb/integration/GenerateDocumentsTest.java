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
    private final String mark = "gen-" + UUID.randomUUID();

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM Movie WHERE title = ?", mark);
    }

    @Test
    void postingThePromptStoresOneOfEachDocumentAndTheLinks() throws Exception {
        var http = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
        var csrf = new ObjectMapper().readTree(send(http, "GET", "/api/auth/csrf", null, null, null, null).body());
        String header = csrf.get("headerName").asText();
        String token = csrf.get("token").asText();
        String login = "login-" + mark.substring(4, 16);
        String generatedEmail = mark + "@generated.test";
        assertThat(send(http, "POST", "/api/auth/register", "application/json",
                "{\"username\":\"" + login + "\",\"email\":\"" + login + "@example.test\",\"password\":\"secret\"}",
                header, token).statusCode()).isEqualTo(201);
        assertThat(send(http, "POST", "/api/auth/login", "application/json",
                "{\"email\":\"" + login + "@example.test\",\"password\":\"secret\"}",
                header, token).statusCode()).isEqualTo(200);
        assertThat(send(http, "POST", "/generate", "text/plain", """
                Use these exact values: movie title %s, username %s, email %s, award name %s, first name %s.
                Include one watchlist, one nomination, and one credit.
                """.formatted(mark, mark, generatedEmail, mark, mark), header, token).statusCode()).isEqualTo(200);

        Integer movieId = jdbc.queryForObject("SELECT movie_id FROM Movie WHERE title = ?", Integer.class, mark);
        Integer userId = jdbc.queryForObject("SELECT user_id FROM AppUser WHERE email = ?", Integer.class, generatedEmail);
        Integer personId = jdbc.queryForObject("SELECT person_id FROM Person WHERE first_name = ?", Integer.class, mark);
        Integer awardId = jdbc.queryForObject("SELECT award_id FROM Award WHERE name = ?", Integer.class, mark);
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
