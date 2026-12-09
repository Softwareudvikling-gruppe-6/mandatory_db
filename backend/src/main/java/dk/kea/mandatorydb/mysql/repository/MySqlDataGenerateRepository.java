package dk.kea.mandatorydb.mysql.repository;

import com.fasterxml.jackson.databind.JsonNode;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Award;
import dk.kea.mandatorydb.mysql.model.AwardNomination;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.MoviePerson;
import dk.kea.mandatorydb.mysql.model.MoviePersonRole;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.mysql.model.Watchlist;
import dk.kea.mandatorydb.mysql.model.WatchlistMovie;
import dk.kea.mandatorydb.repository.DataGenerateRepository;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@Profile("mysql")
public class MySqlDataGenerateRepository implements DataGenerateRepository {
    private final EntityManager entityManager;

    public MySqlDataGenerateRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void save(JsonNode document) {
        Map<Integer, Movie> movies = new HashMap<>();
        for (JsonNode node : document.path("movies")) {
            Movie movie = new Movie(text(node, "title"), text(node, "description"),
                    LocalDate.parse(text(node, "releaseDate")), node.path("runtimeMinutes").asInt());
            entityManager.persist(movie);
            movies.put(node.path("_id").asInt(), movie);
        }
        AppUser user = null;
        for (JsonNode node : document.path("users")) {
            user = new AppUser(text(node, "username"), text(node, "email"),
                    text(node, "passwordHash"), node.path("isActive").asBoolean());
            entityManager.persist(user);
        }
        Map<Integer, Person> people = new HashMap<>();
        for (JsonNode node : document.path("people")) {
            Person person = new Person(text(node, "firstName"), text(node, "lastName"), text(node, "biography"));
            entityManager.persist(person);
            people.put(node.path("_id").asInt(), person);
        }
        Award award = new Award(text(document.path("awards"), "name"), text(document.path("awards"), "organization"));
        entityManager.persist(award);
        entityManager.flush();
        JsonNode list = document.path("users").get(document.path("users").size() - 1).path("watchlists").get(0);
        Watchlist watchlist = new Watchlist(
                user, text(list, "name"), text(list, "description"), list.path("isPublic").asBoolean());
        entityManager.persist(watchlist);
        entityManager.flush();
        int lastMovie = document.path("movies").get(document.path("movies").size() - 1).path("_id").asInt();
        entityManager.persist(new WatchlistMovie(watchlist, movies.get(lastMovie)));
        for (JsonNode nomination : document.path("awards").path("nominations")) {
            Movie film = linked(movies, nomination, "movieId");
            Person nominee = linked(people, nomination, "personId");
            if (film == null && nominee == null) {
                throw new IllegalStateException("A nomination needs a movie or a person");
            }
            entityManager.persist(new AwardNomination(award, film, nominee, text(nomination, "category"),
                    nomination.path("awardYear").asInt(), nomination.path("isWinner").asBoolean()));
        }
        for (JsonNode movieNode : document.path("movies")) {
            Movie movie = movies.get(movieNode.path("_id").asInt());
            for (JsonNode credit : movieNode.path("crew")) {
                entityManager.persist(new MoviePerson(movie, linked(people, credit.path("person"), "personId"),
                        MoviePersonRole.valueOf(text(credit, "roleType"))));
            }
        }
    }

    @Override
    public List<Map<String, Object>> peopleWithPlaceholderBiography() {
        List<Person> people = entityManager.createQuery(
                        "select p from Person p where p.biography = :biography", Person.class)
                .setParameter("biography", PLACEHOLDER_BIOGRAPHY)
                .setMaxResults(8)
                .getResultList();
        var rows = new ArrayList<Map<String, Object>>();
        for (Person person : people) {
            rows.add(Map.of(
                    "_id", person.getPersonId(),
                    "firstName", person.getFirstName(),
                    "lastName", person.getLastName()));
        }
        return rows;
    }

    @Override
    @Transactional
    public void saveBiographies(JsonNode document) {
        for (JsonNode person : document.path("people")) {
            String biography = text(person, "biography");
            if (biography == null) {
                throw new IllegalStateException("A biography is missing");
            }
            int updated = entityManager.createQuery(
                            "update Person p set p.biography = :biography where p.personId = :id")
                    .setParameter("biography", biography)
                    .setParameter("id", person.path("_id").asInt())
                    .executeUpdate();
            if (updated != 1) {
                throw new IllegalStateException("_id " + person.path("_id").asInt() + " is not in this set");
            }
        }
    }

    private static <T> T linked(Map<Integer, T> rows, JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isNull() || value.isMissingNode()) {
            return null;
        }
        T found = rows.get(value.asInt());
        if (found == null) {
            throw new IllegalStateException(field + " " + value.asInt() + " is not in this set");
        }
        return found;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
