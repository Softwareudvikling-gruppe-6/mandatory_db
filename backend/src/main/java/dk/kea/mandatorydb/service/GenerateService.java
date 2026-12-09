package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.context.annotation.Profile;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Award;
import dk.kea.mandatorydb.mysql.model.AwardNomination;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.MoviePerson;
import dk.kea.mandatorydb.mysql.model.MoviePersonRole;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.mysql.model.Watchlist;
import dk.kea.mandatorydb.mysql.model.WatchlistMovie;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Profile("mysql")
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
        Map<Integer, Movie> movies = new HashMap<>();
        for (JsonNode node : doc.path("movies")) {
            Movie movie = new Movie(text(node, "title"), text(node, "description"),
                    LocalDate.parse(text(node, "releaseDate")), node.path("runtimeMinutes").asInt());
            entityManager.persist(movie);
            movies.put(node.path("movieId").asInt(), movie);
        }
        AppUser user = null;
        for (JsonNode node : doc.path("users")) {
            user = new AppUser(text(node, "username"), text(node, "email"),
                    text(node, "passwordHash"), node.path("isActive").asBoolean());
            entityManager.persist(user);
        }
        Map<Integer, Person> people = new HashMap<>();
        for (JsonNode node : doc.path("people")) {
            Person person = new Person(text(node, "firstName"), text(node, "lastName"), text(node, "biography"));
            entityManager.persist(person);
            people.put(node.path("personId").asInt(), person);
        }
        Award award = new Award(
                text(doc.path("awards"), "name"),
                text(doc.path("awards"), "organization"));
        entityManager.persist(award);
        entityManager.flush();
        JsonNode list = doc.path("users").get(doc.path("users").size() - 1).path("watchlists").get(0);
        Watchlist watchlist = new Watchlist(
                user, text(list, "name"), text(list, "description"), list.path("isPublic").asBoolean());
        entityManager.persist(watchlist);
        entityManager.flush();
        entityManager.persist(new WatchlistMovie(watchlist, movies.get(doc.path("movies").get(doc.path("movies").size() - 1).path("movieId").asInt())));
        for (JsonNode nomination : doc.path("awards").path("nominations")) {
            Movie film = linked(movies, nomination, "movieId");
            Person nominee = linked(people, nomination, "personId");
            if (film == null && nominee == null) throw new IllegalStateException("A nomination needs a movie or a person");
            entityManager.persist(new AwardNomination(award, film, nominee, text(nomination, "category"),
                    nomination.path("awardYear").asInt(), nomination.path("isWinner").asBoolean()));
        }
        for (JsonNode movieNode : doc.path("movies")) {
            Movie movie = movies.get(movieNode.path("movieId").asInt());
            for (JsonNode credit : movieNode.path("crew")) {
                Person person = linked(people, credit.path("person"), "personId");
                if (person == null) {
                    throw new IllegalStateException("A crew credit needs a person");
                }
                entityManager.persist(new MoviePerson(movie, person,
                        MoviePersonRole.valueOf(text(credit, "roleType"))));
            }
        }
    }

    @Transactional
    public void enrich() throws Exception {
        var people = new ArrayList<PersonDocument>();
        List<Object[]> rows = entityManager.createQuery("""
                select p.personId, p.firstName, p.lastName, p.birthDate, p.deathDate, p.biography
                from Person p where p.biography = :biography""", Object[].class)
                .setParameter("biography", OpenRouter.PLACEHOLDER_BIOGRAPHY).setMaxResults(8).getResultList();
        for (Object[] row : rows) {
            people.add(new PersonDocument((Integer) row[0], (String) row[1], (String) row[2],
                    row[3] == null ? null : row[3].toString(),
                    row[4] == null ? null : row[4].toString(), (String) row[5]));
        }
        if (people.isEmpty()) {
            return;
        }
        for (PersonDocument person : openRouter.biographies(people)) {
            if (person.biography() == null) {
                throw new IllegalStateException("A biography is missing");
            }
            int updated = entityManager.createQuery(
                    "update Person p set p.biography = :biography where p.personId = :id")
                    .setParameter("biography", person.biography())
                    .setParameter("id", person.personId()).executeUpdate();
            if (updated != 1) {
                throw new IllegalStateException("personId " + person.personId() + " is not in this set");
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
