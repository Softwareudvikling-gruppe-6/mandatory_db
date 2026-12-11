package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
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
    private final PersonRepository people;

    public GenerateService(OpenRouter openRouter, MovieService movies, UserRepository users,
                           WatchlistService watchlists, PersonRepository people) {
        this.openRouter = openRouter;
        this.movies = movies;
        this.users = users;
        this.watchlists = watchlists;
        this.people = people;
    }

    public String generate() throws Exception {
        return generate(openRouter.movieDocuments());
    }

    public String generate(String documents) throws Exception {
        Batch batch = new ObjectMapper().readValue(documents, Batch.class);
        var movieIds = new HashMap<Integer, Integer>();
        for (var movie : batch.movies()) {
            var request = new MovieRequest(
                    movie.title(),
                    movie.description(),
                    LocalDate.parse(movie.releaseDate()),
                    movie.runtimeMinutes());
            int storedId = movies.createMovie(request).movieId();
            movieIds.put(movie.movieId(), storedId);
        }
        UserDocument user = batch.users().getLast();
        users.register(user.username(), user.email(), user.passwordHash());
        int userId = users.findActiveByEmail(user.email()).orElseThrow().userId();
        UserDocument.Watchlist list = user.watchlists().getFirst();
        var watchlist = new WatchlistRequest(list.name(), list.description(), list.isPublic());
        int watchlistId = watchlists.createWatchlist(userId, watchlist).watchlistId();
        int movieId = movieIds.get(batch.movies().getLast().movieId());
        watchlists.addMovie(watchlistId, movieId, userId);
        return user.email();
    }

    public void enrich() throws Exception {
        var stored = people.randomPerson().orElse(null);
        if (stored == null) return;
        var model = new ObjectMapper().readValue(openRouter.person(stored), PersonDocument.class);
        people.save(new PersonDocument(stored.personId(),
                keep(stored.firstName(), model.firstName()),
                keep(stored.lastName(), model.lastName()),
                date(keep(stored.birthDate(), model.birthDate())),
                date(keep(stored.deathDate(), model.deathDate())),
                keep(stored.biography(), model.biography())));
    }

    private static String keep(String stored, String model) {
        if (stored != null && !stored.isBlank()) return stored;
        return model == null || model.isBlank() ? stored : model;
    }

    private static LocalDate parsed(String value) {
        return value == null || value.isBlank() ? null : LocalDate.parse(value);
    }

    private static String date(String value) {
        var day = parsed(value);
        return day == null ? null : day.toString();
    }
}
