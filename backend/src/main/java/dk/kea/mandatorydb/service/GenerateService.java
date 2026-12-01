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
        Movie movie = null;
        for (JsonNode node : doc.path("movies")) {
            movie = new Movie(text(node, "title"), text(node, "description"),
                    LocalDate.parse(text(node, "release_date")), node.path("runtime_minutes").asInt());
            entityManager.persist(movie);
        }
        AppUser user = null;
        for (JsonNode node : doc.path("users")) {
            user = new AppUser(text(node, "username"), text(node, "email"),
                    text(node, "password_hash"), node.path("is_active").asBoolean());
            entityManager.persist(user);
        }
        Person person = null;
        for (JsonNode node : doc.path("people")) {
            person = new Person(text(node, "first_name"), text(node, "last_name"), text(node, "biography"));
            entityManager.persist(person);
        }
        Award award = new Award(
                text(doc.path("awards"), "name"),
                text(doc.path("awards"), "organization"));
        entityManager.persist(award);
        entityManager.flush();
        JsonNode list = doc.path("users").get(doc.path("users").size() - 1).path("watchlists").get(0);
        Watchlist watchlist = new Watchlist(
                user, text(list, "name"), text(list, "description"), list.path("is_public").asBoolean());
        entityManager.persist(watchlist);
        entityManager.flush();
        entityManager.persist(new WatchlistMovie(watchlist, movie));
        JsonNode nomination = doc.path("awards").path("nominations").get(0);
        entityManager.persist(new AwardNomination(
                award, movie, person, text(nomination, "category"),
                nomination.path("award_year").asInt(), nomination.path("is_winner").asBoolean()));
        JsonNode credit = doc.path("people").get(doc.path("people").size() - 1).path("credits").get(0);
        entityManager.persist(new MoviePerson(movie, person, MoviePersonRole.valueOf(text(credit, "role_type"))));
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
