package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.controller.GenerateController;
import dk.kea.mandatorydb.dto.generate.GenerateRequest;
import dk.kea.mandatorydb.service.OpenRouter;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@SpringBootTest
@EnabledIfEnvironmentVariable(named = "RUN_DB_INTEGRATION_TESTS", matches = "true")
class GenerateDocumentsTest {
    @MockitoBean OpenRouter openRouter;
    @Autowired GenerateController generate;
    @Autowired JdbcTemplate jdbc;

    private final String mark = "gen-" + UUID.randomUUID();

    @AfterEach
    void cleanup() {
        jdbc.update("DELETE FROM Movie WHERE title = ?", mark);
    }

    @Test
    void storesOneOfEachDocumentAndTheLinks() throws Exception {
        when(openRouter.movieDocuments(any())).thenReturn("""
                {"movies":{"title":"%s","description":"A fake film","release_year":1999,"runtime_minutes":100},
                "users":{"username":"%s","email":"%s@example.test","password_hash":"redacted","is_active":true,
                "watchlists":[{"name":"Later","is_public":false}]},
                "awards":{"name":"%s","nominations":[{"category":"Best Film","award_year":1999,"is_winner":true}]},
                "people":{"first_name":"%s","last_name":"Lovelace","credits":[{"role_type":"DIRECTOR"}]}}
                """.formatted(mark, mark, mark, mark, mark));

        generate.generate(new GenerateRequest("a film"));

        Integer movieId = jdbc.queryForObject("SELECT movie_id FROM Movie WHERE title = ?", Integer.class, mark);
        Integer userId = jdbc.queryForObject("SELECT user_id FROM AppUser WHERE email = ?", Integer.class, mark + "@example.test");
        Integer personId = jdbc.queryForObject("SELECT person_id FROM Person WHERE first_name = ?", Integer.class, mark);
        Integer awardId = jdbc.queryForObject("SELECT award_id FROM Award WHERE name = ?", Integer.class, mark);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM Watchlist w
                JOIN WatchlistMovie wm ON wm.watchlist_id = w.watchlist_id
                WHERE w.user_id = ? AND wm.movie_id = ?
                """, Integer.class, userId, movieId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT COUNT(*) FROM AwardNomination
                WHERE award_id = ? AND movie_id = ? AND person_id = ?
                """, Integer.class, awardId, movieId, personId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("""
                SELECT role_type FROM MoviePerson WHERE movie_id = ? AND person_id = ?
                """, String.class, movieId, personId)).isEqualTo("DIRECTOR");
    }
}
