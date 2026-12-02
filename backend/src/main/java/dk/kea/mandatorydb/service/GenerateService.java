package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.model.AppUser;
import dk.kea.mandatorydb.model.Award;
import dk.kea.mandatorydb.model.AwardNomination;
import dk.kea.mandatorydb.model.Movie;
import dk.kea.mandatorydb.model.MoviePerson;
import dk.kea.mandatorydb.model.MoviePersonRole;
import dk.kea.mandatorydb.model.Person;
import dk.kea.mandatorydb.model.Watchlist;
import dk.kea.mandatorydb.model.WatchlistMovie;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final EntityManager entityManager;

    public GenerateService(OpenRouter openRouter, EntityManager entityManager) {
        this.openRouter = openRouter;
        this.entityManager = entityManager;
    }

    @Transactional
    public void generate() throws Exception {
        JsonNode doc = new ObjectMapper().readTree(openRouter.movieDocuments());
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        Map<Integer, Movie> movies = new HashMap<>();
        for (JsonNode node : doc.path("movies")) {
            Movie movie = new Movie(text(node, "title"), text(node, "description"),
                    LocalDate.parse(text(node, "release_date")), node.path("runtime_minutes").asInt());
            entityManager.persist(movie);
            movies.put(node.path("_id").asInt(), movie);
        }
        AppUser user = null;
        for (JsonNode node : doc.path("users")) {
            user = new AppUser(text(node, "username") + suffix, suffix + "." + text(node, "email"),
                    text(node, "password_hash"), node.path("is_active").asBoolean());
            entityManager.persist(user);
        }
        Map<Integer, Person> people = new HashMap<>();
        for (JsonNode node : doc.path("people")) {
            Person person = new Person(text(node, "first_name"), text(node, "last_name"), text(node, "biography"));
            entityManager.persist(person);
            people.put(node.path("_id").asInt(), person);
        }
        Award award = new Award(
                text(doc.path("awards"), "name") + " " + suffix,
                text(doc.path("awards"), "organization"));
        entityManager.persist(award);
        entityManager.flush();
        JsonNode list = doc.path("users").get(doc.path("users").size() - 1).path("watchlists").get(0);
        Watchlist watchlist = new Watchlist(
                user, text(list, "name"), text(list, "description"), list.path("is_public").asBoolean());
        entityManager.persist(watchlist);
        entityManager.flush();
        entityManager.persist(new WatchlistMovie(watchlist, movies.get(doc.path("movies").get(doc.path("movies").size() - 1).path("_id").asInt())));
        for (JsonNode nomination : doc.path("awards").path("nominations")) {
            Movie film = linked(movies, nomination, "movie_id");
            Person nominee = linked(people, nomination, "person_id");
            if (film == null && nominee == null) throw new IllegalStateException("A nomination needs a movie or a person");
            entityManager.persist(new AwardNomination(award, film, nominee, text(nomination, "category"),
                    nomination.path("award_year").asInt(), nomination.path("is_winner").asBoolean()));
        }
        for (JsonNode node : doc.path("people")) {
            Person person = people.get(node.path("_id").asInt());
            for (JsonNode credit : node.path("credits")) {
                entityManager.persist(new MoviePerson(linked(movies, credit, "movie_id"), person,
                        MoviePersonRole.valueOf(text(credit, "role_type"))));
            }
        }
    }

    private static <T> T linked(Map<Integer, T> rows, JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isNull() || value.isMissingNode()) return null;
        T found = rows.get(value.asInt());
        if (found == null) throw new IllegalStateException(field + " " + value.asInt() + " is not in this set");
        return found;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
