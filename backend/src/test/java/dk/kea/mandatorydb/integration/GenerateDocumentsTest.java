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
    private Integer movieBefore;
    private Integer userBefore;
    private Integer personBefore;
    private Integer awardBefore;
    private Integer characterBefore;
    private Integer companyBefore;
    private Integer franchiseBefore;
    private Integer genreBefore;
    private Integer languageBefore;
    private Integer countryBefore;

    @AfterEach
    void cleanup() {
        if (movieBefore == null) return;
        jdbc.update("DELETE FROM MovieCharacterCasting WHERE movie_id > ? OR person_id > ? OR character_id > ?", movieBefore, personBefore, characterBefore);
        jdbc.update("DELETE FROM MovieRelation WHERE movie_id > ? OR related_movie_id > ?", movieBefore, movieBefore);
        jdbc.update("DELETE FROM MoviePerson WHERE movie_id > ? OR person_id > ?", movieBefore, personBefore);
        jdbc.update("DELETE FROM MovieGenre WHERE movie_id > ?", movieBefore);
        jdbc.update("DELETE FROM MovieCountry WHERE movie_id > ?", movieBefore);
        jdbc.update("DELETE FROM MovieLanguage WHERE movie_id > ?", movieBefore);
        jdbc.update("DELETE FROM MovieProductionCompany WHERE movie_id > ?", movieBefore);
        jdbc.update("DELETE FROM Review WHERE movie_id > ? OR user_id > ?", movieBefore, userBefore);
        jdbc.update("DELETE FROM Rating WHERE movie_id > ? OR user_id > ?", movieBefore, userBefore);
        jdbc.update("DELETE FROM WatchlistMovie WHERE movie_id > ? OR watchlist_id IN (SELECT watchlist_id FROM Watchlist WHERE user_id > ?)", movieBefore, userBefore);
        jdbc.update("DELETE FROM AwardNomination WHERE movie_id > ? OR person_id > ? OR award_id > ?", movieBefore, personBefore, awardBefore);
        jdbc.update("DELETE FROM Watchlist WHERE user_id > ?", userBefore);
        jdbc.update("DELETE FROM Movie WHERE movie_id > ?", movieBefore);
        jdbc.update("DELETE FROM Person WHERE person_id > ?", personBefore);
        jdbc.update("DELETE FROM AppUser WHERE user_id > ?", userBefore);
        jdbc.update("DELETE FROM Award WHERE award_id > ?", awardBefore);
        jdbc.update("DELETE FROM MovieCharacter WHERE character_id > ?", characterBefore);
        jdbc.update("DELETE FROM ProductionCompany WHERE company_id > ?", companyBefore);
        jdbc.update("DELETE FROM Franchise WHERE franchise_id > ?", franchiseBefore);
        jdbc.update("DELETE FROM Genre WHERE genre_id > ?", genreBefore);
        jdbc.update("DELETE FROM Language WHERE language_id > ?", languageBefore);
        jdbc.update("DELETE FROM Country WHERE country_id > ?", countryBefore);
    }

    @Test
    void postingGenerateStoresTheSetAndTheLinks() throws Exception {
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
        movieBefore = max("Movie", "movie_id");
        userBefore = max("AppUser", "user_id");
        personBefore = max("Person", "person_id");
        awardBefore = max("Award", "award_id");
        characterBefore = max("MovieCharacter", "character_id");
        companyBefore = max("ProductionCompany", "company_id");
        franchiseBefore = max("Franchise", "franchise_id");
        genreBefore = max("Genre", "genre_id");
        languageBefore = max("Language", "language_id");
        countryBefore = max("Country", "country_id");
        assertThat(send(http, "POST", "/generate", null, null, header, token).statusCode()).isEqualTo(200);
        assertThat(count("SELECT COUNT(*) FROM Movie WHERE movie_id > ?", movieBefore)).isGreaterThanOrEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM Person WHERE person_id > ?", personBefore)).isGreaterThanOrEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM AppUser WHERE user_id > ?", userBefore)).isGreaterThanOrEqualTo(2);
        assertThat(count("SELECT COUNT(*) FROM MovieGenre WHERE movie_id > ?", movieBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM MoviePerson WHERE movie_id > ?", movieBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM MovieCharacterCasting WHERE movie_id > ?", movieBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM Review WHERE movie_id > ?", movieBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("SELECT COUNT(*) FROM Rating WHERE movie_id > ?", movieBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("""
                SELECT COUNT(*) FROM WatchlistMovie wm
                JOIN Watchlist w ON w.watchlist_id = wm.watchlist_id
                WHERE w.user_id > ?
                """, userBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("""
                SELECT COUNT(*) FROM AwardNomination
                WHERE movie_id > ? OR person_id > ?
                """, movieBefore, personBefore)).isGreaterThanOrEqualTo(1);
        assertThat(count("""
                SELECT COUNT(*) FROM (
                    SELECT genre_id FROM MovieGenre WHERE movie_id > ? GROUP BY genre_id HAVING COUNT(*) >= 2
                ) shared
                """, movieBefore)).isGreaterThanOrEqualTo(1);
    }

    private Integer max(String table, String column) {
        return jdbc.queryForObject("SELECT COALESCE(MAX(" + column + "), 0) FROM " + table, Integer.class);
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
