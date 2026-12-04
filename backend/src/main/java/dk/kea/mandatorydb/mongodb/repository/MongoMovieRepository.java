package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.pull;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.ClientSession;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.Sorts;
import dk.kea.mandatorydb.dto.movie.MovieDetailsResponse;
import dk.kea.mandatorydb.dto.movie.MovieGenreResponse;
import dk.kea.mandatorydb.dto.movie.MovieRatingResponse;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.movie.MovieResponse;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.CatalogEntryDocument;
import dk.kea.mandatorydb.mongodb.model.MovieAuditDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.repository.MovieRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.bson.Document;
import org.bson.types.Decimal128;
import org.springframework.context.annotation.Profile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * Writes are targeted updates, so the fields and arrays the migrator wrote, such as genres, cast and
 * budget, are kept.
 */
@Repository
@Profile("mongodb")
public class MongoMovieRepository implements MovieRepository {

    static final String CHANGED_BY = "app@backend-mongodb";

    /** The database computes the average from ratingSummary. It is null when the movie has no ratings. */
    private static final Document AVERAGE = new Document("$cond", List.of(
            new Document("$gt", List.of("$ratingSummary.count", 0)),
            new Document("$divide", List.of("$ratingSummary.sum", "$ratingSummary.count")),
            new Document("$literal", null)));

    private final MongoMovieDbRepository movieRepository;
    private final MongoSupport mongo;
    private final JsonMapper json;

    public MongoMovieRepository(MongoMovieDbRepository movieRepository, MongoSupport mongo, JsonMapper json) {
        this.movieRepository = movieRepository;
        this.mongo = mongo;
        this.json = json;
    }

    @Override
    public MovieResponse create(MovieRequest request) {
        int movieId = (int) mongo.nextId("movie", "movies", "_id");
        var movie = new MovieDocument(movieId, request.title().trim(), null, request.description(),
                date(request.releaseDate()), request.runtimeMinutes(), null, null, null, null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), new MovieDocument.RatingSummary(0, BigDecimal.ZERO));
        return mongo.transaction(session -> {
            mongo.collection("movies").insertOne(session, mongo.document(movie));
            audit(session, movieId, "INSERT", null, movie);
            return toResponse(movie);
        });
    }

    @Override
    public Optional<MovieResponse> findById(int movieId) {
        return movieRepository.findById(movieId).map(MongoMovieRepository::toResponse);
    }

    @Override
    public Page<MovieResponse> findMovies(String title, Integer year, Pageable pageable) {
        boolean hasTitle = title != null && !title.isBlank();
        String start = year == null ? null : LocalDate.of(year, 1, 1).toString();
        String end = year == null ? null : LocalDate.of(year, 12, 31).toString();
        Page<MovieDocument> movies;
        if (hasTitle && year != null) {
            movies = movieRepository.findByTitleRegexAndReleaseDateBetween(Pattern.quote(title.trim()), start, end, pageable);
        } else if (hasTitle) {
            movies = movieRepository.findByTitleContainingIgnoreCase(title.trim(), pageable);
        } else if (year != null) {
            movies = movieRepository.findByReleaseDateBetween(start, end, pageable);
        } else {
            movies = movieRepository.findAll(pageable);
        }
        return movies.map(MongoMovieRepository::toResponse);
    }

    @Override
    public Optional<MovieResponse> update(int movieId, MovieRequest request) {
        return mongo.transaction(session -> {
            var movies = mongo.collection("movies");
            MovieDocument before = mongo.read(MovieDocument.class, movies.find(session, eq("_id", movieId)).first());
            if (before == null) {
                return Optional.empty();
            }
            var result = movies.updateOne(session, eq("_id", movieId), combine(
                    set("title", request.title().trim()),
                    set("description", request.description()),
                    set("releaseDate", date(request.releaseDate())),
                    set("runtimeMinutes", request.runtimeMinutes())));
            MovieDocument after = mongo.read(MovieDocument.class, movies.find(session, eq("_id", movieId)).first());
            // Like the MySQL trigger, an update that changes nothing is not audited.
            if (result.getModifiedCount() > 0) {
                audit(session, movieId, "UPDATE", before, after);
            }
            return Optional.of(toResponse(after));
        });
    }

    /**
     * Removes the same data as ON DELETE CASCADE in MySQL. That is both copies of the ratings and
     * reviews, watchlist entries, relations from other movies and the nominations of the movie. The
     * audit history stays.
     */
    @Override
    public boolean delete(int movieId) {
        return mongo.transaction(session -> {
            MovieDocument before = mongo.read(MovieDocument.class,
                    mongo.collection("movies").findOneAndDelete(session, eq("_id", movieId)));
            if (before == null) {
                return false;
            }
            var users = mongo.collection("users");
            users.updateMany(session, eq("ratings.movieId", movieId), pull("ratings", eq("movieId", movieId)));
            users.updateMany(session, eq("reviews.movieId", movieId), pull("reviews", eq("movieId", movieId)));
            users.updateMany(session, eq("watchlists.movies.movieId", movieId),
                    pull("watchlists.$[].movies", eq("movieId", movieId)));
            mongo.collection("awards").updateMany(session, eq("nominations.movieId", movieId),
                    pull("nominations", eq("movieId", movieId)));
            mongo.collection("movies").updateMany(session, eq("relations.relatedMovieId", movieId),
                    pull("relations", eq("relatedMovieId", movieId)));
            audit(session, movieId, "DELETE", before, null);
            return true;
        });
    }

    /**
     * MySQL writes audit rows with triggers. Here the audit document is written in the same
     * transaction as the change.
     */
    private void audit(ClientSession session, int movieId, String action, MovieDocument before, MovieDocument after) {
        var entry = new MovieAuditDocument(mongo.nextId("movieAudit", "movieAudit", "_id"), movieId, action,
                CHANGED_BY, MongoSupport.now(), snapshot(before), snapshot(after));
        mongo.collection("movieAudit").insertOne(session, mongo.document(entry));
    }

    /** Uses the same JSON keys as the audit rows in MySQL. */
    private String snapshot(MovieDocument movie) {
        if (movie == null) {
            return null;
        }
        var data = new LinkedHashMap<String, Object>();
        data.put("title", movie.title());
        data.put("original_title", movie.originalTitle());
        data.put("description", movie.description());
        data.put("release_date", movie.releaseDate());
        data.put("runtime_minutes", movie.runtimeMinutes());
        data.put("age_rating", movie.ageRating());
        data.put("budget", movie.budget());
        data.put("revenue", movie.revenue());
        data.put("franchise_id", movie.franchise() == null ? null : movie.franchise().franchiseId());
        return json.writeValueAsString(data);
    }

    /**
     * The genre is looked up in the small catalog first, so the movie query can use the genres.name
     * index.
     */
    @Override
    public List<MovieGenreResponse> findMoviesByGenre(String genre, int size, long offset) {
        CatalogEntryDocument entry = mongo.read(CatalogEntryDocument.class, mongo.collection("catalogEntries")
                .find(and(eq("type", "genre"), eq("name", genre)))
                .collation(MongoSupport.CASE_INSENSITIVE).first());
        if (entry == null) {
            return List.of();
        }
        var result = new ArrayList<MovieGenreResponse>();
        for (Document stored : mongo.collection("movies").find(eq("genres.name", entry.name()))
                .projection(Projections.include("title", "releaseDate"))
                .sort(Sorts.ascending("releaseDate", "_id"))
                .skip(Math.toIntExact(offset)).limit(size)) {
            MovieDocument movie = mongo.read(MovieDocument.class, stored);
            result.add(new MovieGenreResponse(movie.movieId(), movie.title(), localDate(movie.releaseDate()),
                    entry.name()));
        }
        return result;
    }

    @Override
    public double averageRating(int movieId) {
        Document row = mongo.collection("movies").aggregate(List.of(
                new Document("$match", new Document("_id", movieId)),
                new Document("$project", new Document("average", AVERAGE)))).first();
        BigDecimal average = row == null ? null : rounded(row.get("average"));
        return average == null ? 0.0 : average.doubleValue();
    }

    @Override
    public List<MovieDetailsResponse> movieDetails(int movieId) {
        Document row = mongo.collection("movies").aggregate(List.of(
                new Document("$match", new Document("_id", movieId)),
                new Document("$project", new Document("title", 1).append("originalTitle", 1)
                        .append("description", 1).append("releaseDate", 1).append("runtimeMinutes", 1)
                        .append("ageRating", 1).append("budget", 1).append("revenue", 1)
                        .append("count", "$ratingSummary.count").append("average", AVERAGE)))).first();
        if (row == null) {
            return List.of();
        }
        MovieDocument movie = mongo.read(MovieDocument.class, row);
        BigDecimal average = rounded(row.get("average"));
        return List.of(new MovieDetailsResponse(movieId, movie.title(), movie.originalTitle(), movie.description(),
                localDate(movie.releaseDate()), movie.runtimeMinutes(), movie.ageRating(), movie.budget(),
                movie.revenue(), average == null ? BigDecimal.valueOf(0, 1) : average,
                row.get("count", Number.class).longValue()));
    }

    /** Counterpart of the MovieRatings view in MySQL. */
    @Override
    public List<MovieRatingResponse> ratingsOverview(int size, long offset) {
        var pipeline = List.of(
                new Document("$sort", new Document("_id", 1)),
                new Document("$skip", offset),
                new Document("$limit", size),
                new Document("$project", new Document("title", 1)
                        .append("count", "$ratingSummary.count").append("average", AVERAGE)));
        var result = new ArrayList<MovieRatingResponse>();
        for (Document row : mongo.collection("movies").aggregate(pipeline)) {
            result.add(new MovieRatingResponse(row.getInteger("_id"), row.getString("title"),
                    rounded(row.get("average")), row.get("count", Number.class).longValue()));
        }
        return result;
    }

    private static BigDecimal rounded(Object average) {
        return average instanceof Decimal128 value ? value.bigDecimalValue().setScale(1, RoundingMode.HALF_UP) : null;
    }

    private static String date(LocalDate date) {
        return date == null ? null : date.toString();
    }

    private static LocalDate localDate(String date) {
        return date == null ? null : LocalDate.parse(date);
    }

    private static MovieResponse toResponse(MovieDocument movie) {
        return new MovieResponse(movie.movieId(), movie.title(), movie.description(),
                localDate(movie.releaseDate()), movie.runtimeMinutes());
    }
}
