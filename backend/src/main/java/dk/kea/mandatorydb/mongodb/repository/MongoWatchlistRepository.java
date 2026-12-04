package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.elemMatch;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.exists;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Filters.not;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.pull;
import static com.mongodb.client.model.Updates.push;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.ClientSession;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import com.mongodb.client.model.UpdateOptions;
import dk.kea.mandatorydb.dto.watchlist.WatchlistMovieResponse;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * Watchlists are embedded in the user document, so every change is one atomic update of that document.
 * Movie titles are read from movies when a list is returned.
 */
@Repository
@Profile("mongodb")
public class MongoWatchlistRepository implements WatchlistRepository {

    private static final Logger LOG = LoggerFactory.getLogger(MongoWatchlistRepository.class);
    private static final Comparator<UserDocument.Watchlist> NEWEST_FIRST = Comparator
            .comparing(UserDocument.Watchlist::createdAt)
            .thenComparing(UserDocument.Watchlist::watchlistId).reversed();
    private static final int PREVIEW_SIZE = 10;

    private final MongoSupport mongo;

    public MongoWatchlistRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public WatchlistResponse create(int userId, String name, String description, boolean isPublic) {
        int watchlistId = (int) mongo.nextId("watchlist", "users", "watchlists.watchlistId");
        String createdAt = MongoSupport.now();
        var list = new UserDocument.Watchlist(watchlistId, userId, name, description, isPublic, createdAt, List.of());
        var result = mongo.collection("users").updateOne(
                and(eq("_id", userId), not(elemMatch("watchlists", eq("name", name)))),
                push("watchlists", mongo.document(list)), new UpdateOptions().collation(MongoSupport.CASE_INSENSITIVE));
        if (result.getMatchedCount() == 0) {
            throw conflict();
        }
        return new WatchlistResponse(watchlistId, name, description, isPublic, MongoSupport.time(createdAt), List.of());
    }

    @Override
    public List<WatchlistResponse> findByOwner(int userId, int page, int size) {
        UserDocument user = mongo.read(UserDocument.class, mongo.collection("users").find(eq("_id", userId))
                .projection(Projections.include("watchlists")).first());
        if (user == null) {
            return List.of();
        }
        return user.watchlists().stream().sorted(NEWEST_FIRST)
                .skip((long) page * size).limit(size)
                .map(list -> toResponse(list, 0, PREVIEW_SIZE)).toList();
    }

    @Override
    public WatchlistResponse findVisible(int watchlistId, Integer viewerId, int page, int size) {
        UserDocument.Watchlist list = find(null, eq("watchlists.watchlistId", watchlistId), watchlistId);
        // A private list gives 404 to everyone but its owner.
        if (list == null || !list.isPublic() && (viewerId == null || !viewerId.equals(list.userId()))) {
            throw notFound("Watchlist not found");
        }
        return toResponse(list, page, size);
    }

    @Override
    public WatchlistResponse update(int watchlistId, int userId, String name, String description, Boolean isPublic) {
        Bson changes = combine(set("watchlists.$[w].name", name), set("watchlists.$[w].description", description));
        if (isPublic != null) {
            changes = combine(changes, set("watchlists.$[w].isPublic", isPublic));
        }
        var result = mongo.collection("users").updateOne(
                and(eq("_id", userId), eq("watchlists.watchlistId", watchlistId),
                        not(elemMatch("watchlists", and(eq("name", name), ne("watchlistId", watchlistId))))),
                changes,
                new UpdateOptions().collation(MongoSupport.CASE_INSENSITIVE)
                        .arrayFilters(List.of(eq("w.watchlistId", watchlistId))));
        if (result.getMatchedCount() == 0) {
            requireOwned(null, watchlistId, userId);
            throw conflict();
        }
        return toResponse(requireOwned(null, watchlistId, userId), 0, PREVIEW_SIZE);
    }

    @Override
    public void delete(int watchlistId, int userId) {
        var result = mongo.collection("users").updateOne(
                and(eq("_id", userId), eq("watchlists.watchlistId", watchlistId)),
                pull("watchlists", eq("watchlistId", watchlistId)));
        if (result.getModifiedCount() == 0) {
            throw notFound("Watchlist not found");
        }
    }

    /** A repeated PUT keeps the first addedAt. */
    @Override
    public void addMovie(int watchlistId, int movieId, int userId) {
        requireOwned(null, watchlistId, userId);
        if (mongo.collection("movies").countDocuments(eq("_id", movieId)) == 0) {
            throw notFound("Movie not found");
        }
        mongo.collection("users").updateOne(eq("_id", userId),
                push("watchlists.$[w].movies", mongo.document(new UserDocument.WatchlistMovie(movieId, MongoSupport.now()))),
                new UpdateOptions().arrayFilters(List.of(
                        and(eq("w.watchlistId", watchlistId), ne("w.movies.movieId", movieId)))));
    }

    @Override
    public void removeMovie(int watchlistId, int movieId, int userId) {
        requireOwned(null, watchlistId, userId);
        if (mongo.collection("movies").countDocuments(eq("_id", movieId)) == 0) {
            throw notFound("Movie not found");
        }
        mongo.collection("users").updateOne(eq("_id", userId), pull("watchlists.$[w].movies", eq("movieId", movieId)),
                new UpdateOptions().arrayFilters(List.of(eq("w.watchlistId", watchlistId))));
    }

    /** Replaces the daily V6 event in MySQL. Removes movies from a watchlist once its owner has rated them. */
    @Scheduled(cron = "@daily")
    public void removeRatedMoviesFromWatchlists() {
        var keepUnrated = new Document("$filter", new Document("input", "$$w.movies").append("as", "m")
                .append("cond", new Document("$not", List.of(new Document("$in", List.of("$$m.movieId", "$ratings.movieId"))))));
        var pipeline = List.of(new Document("$set", new Document("watchlists", new Document("$map",
                new Document("input", "$watchlists").append("as", "w").append("in",
                        new Document("$mergeObjects", List.of("$$w", new Document("movies", keepUnrated))))))));
        long changed = mongo.collection("users").updateMany(
                and(exists("watchlists.movies.0"), exists("ratings.0")),
                pipeline).getModifiedCount();
        LOG.info("Watchlist cleanup removed rated movies from the watchlists of {} users", changed);
    }

    private UserDocument.Watchlist requireOwned(ClientSession session, int watchlistId, int userId) {
        UserDocument.Watchlist list = find(session, and(eq("_id", userId), eq("watchlists.watchlistId", watchlistId)), watchlistId);
        if (list == null) {
            throw notFound("Watchlist not found");
        }
        return list;
    }

    /** The list from the user document, found with an elemMatch projection so only that list is read. */
    private UserDocument.Watchlist find(ClientSession session, Bson filter, int watchlistId) {
        var users = mongo.collection("users");
        var query = session == null ? users.find(filter) : users.find(session, filter);
        UserDocument user = mongo.read(UserDocument.class,
                query.projection(Projections.elemMatch("watchlists", eq("watchlistId", watchlistId))).first());
        return user == null ? null : user.watchlists().getFirst();
    }

    private WatchlistResponse toResponse(UserDocument.Watchlist list, int page, int size) {
        List<Integer> ids = list.movies().stream().map(UserDocument.WatchlistMovie::movieId).toList();
        var movies = new ArrayList<WatchlistMovieResponse>();
        if (!ids.isEmpty()) {
            for (Document stored : mongo.collection("movies").find(in("_id", ids))
                    .projection(Projections.include("title")).sort(Sorts.ascending("title", "_id"))
                    .collation(MongoSupport.CASE_INSENSITIVE).skip(page * size).limit(size)) {
                MovieDocument movie = mongo.read(MovieDocument.class, stored);
                movies.add(new WatchlistMovieResponse(movie.movieId(), movie.title()));
            }
        }
        return new WatchlistResponse(list.watchlistId(), list.name(), list.description(), list.isPublic(),
                MongoSupport.time(list.createdAt()), movies);
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "A watchlist with this name already exists");
    }
}
