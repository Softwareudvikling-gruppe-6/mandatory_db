package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.awardnomination.AwardNominationRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.PersonRepository;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import java.time.LocalDate;
import java.util.HashMap;
import org.springframework.stereotype.Service;

@Service
public class GenerateService {
    private final OpenRouter openRouter;
    private final MovieService movies;
    private final UserRepository users;
    private final WatchlistService watchlists;
    private final AwardNominationService nominations;
    private final PersonRepository people;

    public GenerateService(OpenRouter openRouter, MovieService movies, UserRepository users,
                           WatchlistService watchlists, AwardNominationService nominations,
                           PersonRepository people) {
        this.openRouter = openRouter;
        this.movies = movies;
        this.users = users;
        this.watchlists = watchlists;
        this.nominations = nominations;
        this.people = people;
    }

    public void generate() throws Exception {
        Batch batch = new ObjectMapper().readValue(openRouter.movieDocuments(), Batch.class);
        var movieIds = new HashMap<Integer, Integer>();
        for (var movie : batch.movies()) {
            movieIds.put(movie.movieId(), movies.createMovie(new MovieRequest(movie.title(), movie.description(),
                    LocalDate.parse(movie.releaseDate()), movie.runtimeMinutes())).movieId());
        }
        var personIds = new HashMap<Integer, Integer>();
        for (var person : batch.people()) {
            personIds.put(person.personId(), people.create(person.firstName(), person.lastName(), person.biography()));
        }
        int awardId = people.createAward(batch.awards().name(), batch.awards().organization());
        UserDocument user = batch.users().get(batch.users().size() - 1);
        users.register(user.username(), user.email(), user.passwordHash());
        int userId = users.findActiveByEmail(user.email()).orElseThrow().userId();
        UserDocument.Watchlist list = user.watchlists().get(0);
        int watchlistId = watchlists.createWatchlist(userId,
                new WatchlistRequest(list.name(), list.description(), list.isPublic())).watchlistId();
        watchlists.addMovie(watchlistId, movieIds.get(batch.movies().getLast().movieId()), userId);
        for (AwardDocument.Nomination nomination : batch.awards().nominations()) {
            nominations.createNomination(new AwardNominationRequest(awardId, nomination.category(),
                    nomination.awardYear(), stored(movieIds, nomination.movieId()),
                    stored(personIds, nomination.personId()), nomination.isWinner()));
        }
    }

    public void enrich() throws Exception {
        var pending = people.placeholders(OpenRouter.PLACEHOLDER_BIOGRAPHY, 8);
        if (pending.isEmpty()) {
            return;
        }
        for (PersonDocument person : openRouter.biographies(pending)) {
            if (person.biography() == null) {
                throw new IllegalStateException("A biography is missing");
            }
            people.updateBiography(person.personId(), person.biography());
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
