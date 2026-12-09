package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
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
    public void save(Batch batch) {
        Map<Integer, Movie> movies = new HashMap<>();
        for (MovieDocument node : batch.movies()) {
            Movie movie = new Movie(node.title(), node.description(),
                    LocalDate.parse(node.releaseDate()), node.runtimeMinutes());
            entityManager.persist(movie);
            movies.put(node.movieId(), movie);
        }
        AppUser user = null;
        for (UserDocument node : batch.users()) {
            user = new AppUser(node.username(), node.email(), node.passwordHash(), Boolean.TRUE.equals(node.isActive()));
            entityManager.persist(user);
        }
        Map<Integer, Person> people = new HashMap<>();
        for (PersonDocument node : batch.people()) {
            Person person = new Person(node.firstName(), node.lastName(), node.biography());
            entityManager.persist(person);
            people.put(node.personId(), person);
        }
        Award award = new Award(batch.awards().name(), batch.awards().organization());
        entityManager.persist(award);
        entityManager.flush();
        UserDocument.Watchlist list = batch.users().get(batch.users().size() - 1).watchlists().get(0);
        Watchlist watchlist = new Watchlist(user, list.name(), list.description(), Boolean.TRUE.equals(list.isPublic()));
        entityManager.persist(watchlist);
        entityManager.flush();
        Movie last = movies.get(batch.movies().get(batch.movies().size() - 1).movieId());
        entityManager.persist(new WatchlistMovie(watchlist, last));
        for (AwardDocument.Nomination nomination : batch.awards().nominations()) {
            Movie film = linked(movies, nomination.movieId(), "movieId");
            Person nominee = linked(people, nomination.personId(), "personId");
            if (film == null && nominee == null) {
                throw new IllegalStateException("A nomination needs a movie or a person");
            }
            entityManager.persist(new AwardNomination(award, film, nominee, nomination.category(),
                    nomination.awardYear(), Boolean.TRUE.equals(nomination.isWinner())));
        }
        for (MovieDocument movieNode : batch.movies()) {
            Movie movie = movies.get(movieNode.movieId());
            for (MovieDocument.CrewCredit credit : movieNode.crew()) {
                Integer personId = credit.person() == null ? null : credit.person().personId();
                entityManager.persist(new MoviePerson(movie, linked(people, personId, "personId"),
                        MoviePersonRole.valueOf(credit.roleType())));
            }
        }
    }

    @Override
    public List<PersonDocument> peopleWithPlaceholderBiography() {
        List<Object[]> rows = entityManager.createQuery("""
                select p.personId, p.firstName, p.lastName, p.birthDate, p.deathDate, p.biography
                from Person p where p.biography = :biography""", Object[].class)
                .setParameter("biography", PLACEHOLDER_BIOGRAPHY).setMaxResults(8).getResultList();
        var people = new ArrayList<PersonDocument>();
        for (Object[] row : rows) {
            people.add(new PersonDocument((Integer) row[0], (String) row[1], (String) row[2],
                    row[3] == null ? null : row[3].toString(), row[4] == null ? null : row[4].toString(),
                    (String) row[5]));
        }
        return people;
    }

    @Override
    @Transactional
    public void saveBiographies(List<PersonDocument> people) {
        for (PersonDocument person : people) {
            if (person.biography() == null) {
                throw new IllegalStateException("A biography is missing");
            }
            int updated = entityManager.createQuery(
                            "update Person p set p.biography = :biography where p.personId = :id")
                    .setParameter("biography", person.biography()).setParameter("id", person.personId()).executeUpdate();
            if (updated != 1) {
                throw new IllegalStateException("personId " + person.personId() + " is not in this set");
            }
        }
    }

    private static <T> T linked(Map<Integer, T> rows, Integer id, String field) {
        if (id == null) {
            return null;
        }
        T found = rows.get(id);
        if (found == null) {
            throw new IllegalStateException(field + " " + id + " is not in this set");
        }
        return found;
    }
}
