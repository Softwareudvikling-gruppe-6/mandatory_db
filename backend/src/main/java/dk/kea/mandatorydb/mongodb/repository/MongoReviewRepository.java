package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.in;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.pull;
import static com.mongodb.client.model.Updates.push;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.ClientSession;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.Projections;
import com.mongodb.client.model.UpdateOptions;
import dk.kea.mandatorydb.dto.review.ReviewResponse;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.ReviewRepository;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * A review is stored on the movie and on the user, and both copies change in one transaction.
 * Usernames for a page of reviews are read with one query.
 */
@Repository
@Profile("mongodb")
public class MongoReviewRepository implements ReviewRepository {

    private final MongoSupport mongo;

    public MongoReviewRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public ReviewResponse create(int movieId, int userId, String title, String reviewText, boolean containsSpoilers) {
        int reviewId = (int) mongo.nextId("review", "users", "reviews.reviewId");
        return mongo.transaction(session -> {
            String createdAt = MongoSupport.now();
            var movies = mongo.collection("movies");
            var movieCopy = new MovieDocument.Review(reviewId, userId, title, reviewText, createdAt, null,
                    containsSpoilers);
            var changed = movies.updateOne(session, and(eq("_id", movieId), ne("reviews.userId", userId)),
                    push("reviews", mongo.document(movieCopy)));
            if (changed.getMatchedCount() == 0) {
                if (movies.countDocuments(session, eq("_id", movieId)) == 0) {
                    throw notFound("Movie not found");
                }
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this movie");
            }
            var userCopy = new UserDocument.Review(reviewId, movieId, title, reviewText, createdAt, null,
                    containsSpoilers);
            UserDocument user = mongo.read(UserDocument.class, mongo.collection("users").findOneAndUpdate(session,
                    and(eq("_id", userId), ne("reviews.movieId", movieId)), push("reviews", mongo.document(userCopy)),
                    new FindOneAndUpdateOptions().projection(Projections.include("username"))));
            if (user == null) {
                throw new IllegalStateException("User copy of review could not be written for user " + userId);
            }
            return toResponse(userCopy, user.username());
        });
    }

    @Override
    public List<ReviewResponse> findByMovie(int movieId, int page, int size) {
        MovieDocument movie = mongo.read(MovieDocument.class, mongo.collection("movies").find(eq("_id", movieId))
                .projection(Projections.include("reviews")).first());
        if (movie == null) {
            throw notFound("Movie not found");
        }
        List<MovieDocument.Review> reviews = movie.reviews().stream()
                .sorted(Comparator.comparing(MovieDocument.Review::createdAt)
                        .thenComparing(MovieDocument.Review::reviewId).reversed())
                .skip((long) page * size).limit(size).toList();
        Map<Integer, String> usernames = new HashMap<>();
        for (Document stored : mongo.collection("users")
                .find(in("_id", reviews.stream().map(MovieDocument.Review::userId).distinct().toList()))
                .projection(Projections.include("username"))) {
            UserDocument user = mongo.read(UserDocument.class, stored);
            usernames.put(user.userId(), user.username());
        }
        return reviews.stream().map(review -> new ReviewResponse(review.reviewId(), movieId,
                usernames.get(review.userId()), review.title(), review.reviewText(), review.containsSpoilers(),
                MongoSupport.time(review.createdAt()), MongoSupport.time(review.updatedAt()))).toList();
    }

    @Override
    public List<ReviewResponse> findByUser(int userId, int page, int size) {
        UserDocument user = mongo.read(UserDocument.class, mongo.collection("users").find(eq("_id", userId))
                .projection(Projections.include("username", "reviews")).first());
        if (user == null) {
            return List.of();
        }
        return user.reviews().stream()
                .sorted(Comparator.comparing(UserDocument.Review::createdAt)
                        .thenComparing(UserDocument.Review::reviewId).reversed())
                .skip((long) page * size).limit(size)
                .map(review -> toResponse(review, user.username())).toList();
    }

    @Override
    public ReviewResponse findById(int reviewId) {
        UserDocument user = findWithReview(null, eq("reviews.reviewId", reviewId), reviewId);
        if (user == null) {
            throw notFound("Review not found");
        }
        return toResponse(user.reviews().getFirst(), user.username());
    }

    @Override
    public ReviewResponse update(int reviewId, int userId, String title, String reviewText, boolean containsSpoilers) {
        return mongo.transaction(session -> {
            UserDocument user = owned(session, reviewId, userId);
            UserDocument.Review review = user.reviews().getFirst();
            String updatedAt = MongoSupport.now();
            var update = combine(set("reviews.$[r].title", title), set("reviews.$[r].reviewText", reviewText),
                    set("reviews.$[r].containsSpoilers", containsSpoilers), set("reviews.$[r].updatedAt", updatedAt));
            var options = new UpdateOptions().arrayFilters(List.of(eq("r.reviewId", reviewId)));
            var movieCopy = mongo.collection("movies").updateOne(session, eq("_id", review.movieId()), update, options);
            mongo.collection("users").updateOne(session, eq("_id", userId), update, options);
            if (movieCopy.getMatchedCount() != 1) {
                throw new IllegalStateException("Movie copy of review " + reviewId + " is missing");
            }
            return toResponse(new UserDocument.Review(reviewId, review.movieId(), title, reviewText,
                    review.createdAt(), updatedAt, containsSpoilers), user.username());
        });
    }

    @Override
    public void delete(int reviewId, int userId) {
        mongo.transaction(session -> {
            UserDocument user = owned(session, reviewId, userId);
            int movieId = user.reviews().getFirst().movieId();
            var removal = pull("reviews", eq("reviewId", reviewId));
            mongo.collection("users").updateOne(session, eq("_id", userId), removal);
            if (mongo.collection("movies").updateOne(session, eq("_id", movieId), removal).getModifiedCount() != 1) {
                throw new IllegalStateException("Movie copy of review " + reviewId + " is missing");
            }
            return null;
        });
    }

    /** Another user's review gives 404, as in MySQL. */
    private UserDocument owned(ClientSession session, int reviewId, int userId) {
        UserDocument user = findWithReview(session, and(eq("_id", userId), eq("reviews.reviewId", reviewId)), reviewId);
        if (user == null) {
            throw notFound("Review not found");
        }
        return user;
    }

    /** The user with only the requested review in its reviews list. */
    private UserDocument findWithReview(ClientSession session, Bson filter, int reviewId) {
        var users = mongo.collection("users");
        var query = session == null ? users.find(filter) : users.find(session, filter);
        return mongo.read(UserDocument.class, query.projection(Projections.fields(Projections.include("username"),
                Projections.elemMatch("reviews", eq("reviewId", reviewId)))).first());
    }

    private static ReviewResponse toResponse(UserDocument.Review review, String username) {
        return new ReviewResponse(review.reviewId(), review.movieId(), username, review.title(), review.reviewText(),
                review.containsSpoilers(), MongoSupport.time(review.createdAt()), MongoSupport.time(review.updatedAt()));
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
