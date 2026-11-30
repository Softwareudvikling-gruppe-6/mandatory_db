package dk.kea.mandatorydb.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.service.OpenRouter;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.time.LocalDate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class GenerateController {
    private final OpenRouter openRouter;
    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper = new ObjectMapper();

    public GenerateController(OpenRouter openRouter, JdbcTemplate jdbc) {
        this.openRouter = openRouter;
        this.jdbc = jdbc;
    }

    @PostMapping("/generate")
    @Transactional
    public void generate() throws Exception {
        JsonNode doc = mapper.readTree(openRouter.movieDocuments(System.getenv("OPENROUTER_API_KEY"),
                "One movie, one user, one award, and one person. Link the watchlist, nomination, and credit to them."));
        JsonNode movie = doc.path("movies");
        JsonNode user = doc.path("users");
        JsonNode person = doc.path("people");
        JsonNode award = doc.path("awards");
        int movieId = insert("INSERT INTO Movie (title, description, release_date, runtime_minutes) VALUES (?,?,?,?)",
                movie.path("title").asText(), movie.path("description").asText(null),
                LocalDate.of(movie.path("release_year").asInt(2000), 1, 1), movie.path("runtime_minutes").asInt(90));
        int userId = insert("INSERT INTO AppUser (username, email, password_hash, is_active) VALUES (?,?,?,?)",
                user.path("username").asText(), user.path("email").asText(),
                user.path("password_hash").asText("redacted"), user.path("is_active").asBoolean(true));
        int personId = insert("INSERT INTO Person (first_name, last_name, biography) VALUES (?,?,?)",
                person.path("first_name").asText(), person.path("last_name").asText(null), person.path("biography").asText(null));
        int awardId = insert("INSERT INTO Award (name, organization) VALUES (?,?)",
                award.path("name").asText(), award.path("organization").asText(null));
        int watchlistId = insert("INSERT INTO Watchlist (user_id, name, description, is_public) VALUES (?,?,?,?)",
                userId, user.path("watchlists").path(0).path("name").asText("Watchlist"),
                user.path("watchlists").path(0).path("description").asText(null),
                user.path("watchlists").path(0).path("is_public").asBoolean(false));
        jdbc.update("INSERT INTO WatchlistMovie (watchlist_id, movie_id) VALUES (?,?)", watchlistId, movieId);
        JsonNode nomination = award.path("nominations").path(0);
        jdbc.update("""
                INSERT INTO AwardNomination (award_id, movie_id, person_id, category, award_year, is_winner)
                VALUES (?,?,?,?,?,?)
                """, awardId, movieId, personId, nomination.path("category").asText("Film"),
                nomination.path("award_year").asInt(2000), nomination.path("is_winner").asBoolean(false));
        jdbc.update("INSERT INTO MoviePerson (movie_id, person_id, role_type) VALUES (?,?,?)",
                movieId, personId, person.path("credits").path(0).path("role_type").asText("DIRECTOR"));
    }

    private int insert(String sql, Object... args) {
        var keys = new GeneratedKeyHolder();
        jdbc.update(connection -> {
            PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, keys);
        return keys.getKey().intValue();
    }
}
