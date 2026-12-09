package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.mysql.model.Award;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.mysql.repository.JpaAwardRepository;
import dk.kea.mandatorydb.mysql.repository.JpaPersonRepository;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Profile("mysql")
public class GenerateService {
    private final OpenRouter openRouter;
    private final MovieService movies;
    private final UserRepository users;
    private final WatchlistService watchlists;
    private final AwardNominationService nominations;
    private final JpaPersonRepository people;
    private final JpaAwardRepository awards;
    private final EntityManager entityManager;

    public GenerateService(OpenRouter openRouter, MovieService movies, UserRepository users,
                           WatchlistService watchlists, AwardNominationService nominations,
                           JpaPersonRepository people, JpaAwardRepository awards,
                           EntityManager entityManager) {
        this.openRouter = openRouter;
        this.movies = movies;
        this.users = users;
        this.watchlists = watchlists;
        this.nominations = nominations;
        this.people = people;
        this.awards = awards;
        this.entityManager = entityManager;
    }

    @Transactional
    public void generate() throws Exception {
        Batch batch = new ObjectMapper().readValue(openRouter.movieDocuments(), Batch.class);
        var movieIds = new HashMap<Integer, Integer>();
        for (var movie : batch.movies()) {
            movieIds.put(movie.movieId(), movies.createMovie(new MovieRequest(movie.title(), movie.description(),
                    LocalDate.parse(movie.releaseDate()), movie.runtimeMinutes())).movieId());
        }
        var personIds = new HashMap<Integer, Integer>();
        for (var person : batch.people()) {
            personIds.put(person.personId(), people.save(new Person(
                    person.firstName(), person.lastName(), person.biography())).getPersonId());
        }
        Award award = awards.save(new Award(batch.awards().name(), batch.awards().organization()));
        UserDocument user = batch.users().get(batch.users().size() - 1);
        users.register(user.username(), user.email(), user.passwordHash());
        int userId = users.findActiveByEmail(user.email()).orElseThrow().userId();
        UserDocument.Watchlist list = user.watchlists().get(0);
        int watchlistId = watchlists.createWatchlist(userId,
                new WatchlistRequest(list.name(), list.description(), list.isPublic())).watchlistId();
        watchlists.addMovie(watchlistId, movieIds.get(batch.movies().getLast().movieId()), userId);
        for (AwardDocument.Nomination nomination : batch.awards().nominations()) {
            Integer movieId = stored(movieIds, nomination.movieId());
            Integer personId = stored(personIds, nomination.personId());
            nominations.createNomination(new AwardNominationRequest(award.getAwardId(), nomination.category(),
                    nomination.awardYear(), movieId, personId, nomination.isWinner()));
        }
    }

    @Transactional
    public void enrich() throws Exception {
        var found = entityManager.createQuery("""
                select p.personId, p.firstName, p.lastName from Person p
                where p.biography = :biography""", Object[].class)
                .setParameter("biography", OpenRouter.PLACEHOLDER_BIOGRAPHY)
                .setMaxResults(8).getResultList();
        var pending = new ArrayList<PersonDocument>();
        for (Object[] row : found) {
            pending.add(new PersonDocument((Integer) row[0], (String) row[1], (String) row[2],
                    null, null, OpenRouter.PLACEHOLDER_BIOGRAPHY));
        }
        if (pending.isEmpty()) {
            return;
        }
        for (PersonDocument person : openRouter.biographies(pending)) {
            if (person.biography() == null || entityManager.createQuery("""
                    update Person p set p.biography = :biography where p.personId = :id""")
                    .setParameter("biography", person.biography()).setParameter("id", person.personId())
                    .executeUpdate() != 1) {
                throw new IllegalStateException("personId " + person.personId() + " was not updated");
            }
        }
    }

    private static Integer stored(HashMap<Integer, Integer> ids, Integer key) {
        if (key == null) {
            return null;
        }
        Integer found = ids.get(key);
        if (found == null) {
            throw new IllegalStateException(key + " is not in this set");
        }
        return found;
    }
}
