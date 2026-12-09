package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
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

    public GenerateService(OpenRouter openRouter, MovieService movies, UserRepository users,
                           WatchlistService watchlists) {
        this.openRouter = openRouter;
        this.movies = movies;
        this.users = users;
        this.watchlists = watchlists;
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
}
