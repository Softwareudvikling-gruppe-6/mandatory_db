package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.inc;
import static com.mongodb.client.model.Updates.pull;
import static com.mongodb.client.model.Updates.push;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.client.ClientSession;
import com.mongodb.client.model.Projections;
import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.RatingRepository;
import java.math.BigDecimal;
import org.bson.types.Decimal128;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * A rating is stored on the movie and on the user. Every change updates both copies and ratingSummary
 * in one transaction. The update on the movie only matches when the user has not rated it yet, so two
 * concurrent ratings conflict and the second gets 409.
 */
@Repository
@Profile("mongodb")
public class MongoRatingRepository implements RatingRepository {

    private final MongoSupport mongo;

    public MongoRatingRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public RatingResponse createRating(int movieId, int userId, BigDecimal score) {
        int ratingId = (int) mongo.nextId("rating", "users", "ratings.ratingId");
        return mongo.transaction(session -> {
            String createdAt = MongoSupport.now();
            Decimal128 value = new Decimal128(score);
            var movies = mongo.collection("movies");
            var changed = movies.updateOne(session, and(eq("_id", movieId), ne("ratings.userId", userId)), combine(
                    push("ratings", mongo.document(new MovieDocument.Rating(ratingId, userId, score, createdAt))),
                    inc("ratingSummary.count", 1),
                    inc("ratingSummary.sum", value)));
            if (changed.getMatchedCount() == 0) {
                if (movies.countDocuments(session, eq("_id", movieId)) == 0) {
                    throw notFound("Movie not found");
                }
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already rated this movie");
            }
            var userCopy = mongo.collection("users").updateOne(session,
                    and(eq("_id", userId), ne("ratings.movieId", movieId)),
                    push("ratings", mongo.document(new UserDocument.Rating(ratingId, movieId, score, createdAt))));
            if (userCopy.getModifiedCount() != 1) {
                throw new IllegalStateException("User copy of rating could not be written for user " + userId);
            }
            return new RatingResponse(ratingId, movieId, score, MongoSupport.time(createdAt));
        });
    }

    @Override
    public RatingResponse getMyRating(int movieId, int userId) {
        return mongo.transaction(session -> find(session, movieId, userId));
    }

    @Override
    public RatingResponse updateMyRating(int movieId, int userId, BigDecimal score) {
        return mongo.transaction(session -> {
            RatingResponse old = find(session, movieId, userId);
            Decimal128 value = new Decimal128(score);
            // Changing 8.5 to 9.0 adds 0.5 to the sum, and the count stays the same.
            var movie = mongo.collection("movies").updateOne(session,
                    and(eq("_id", movieId), eq("ratings.ratingId", old.ratingId())),
                    combine(set("ratings.$.score", value),
                            inc("ratingSummary.sum", new Decimal128(score.subtract(old.score())))));
            var user = mongo.collection("users").updateOne(session,
                    and(eq("_id", userId), eq("ratings.ratingId", old.ratingId())), set("ratings.$.score", value));
            if (movie.getMatchedCount() != 1 || user.getMatchedCount() != 1) {
                throw new IllegalStateException("Rating " + old.ratingId() + " is missing a copy");
            }
            return new RatingResponse(old.ratingId(), movieId, score, old.createdAt());
        });
    }

    @Override
    public void deleteMyRating(int movieId, int userId) {
        mongo.transaction(session -> {
            RatingResponse old = find(session, movieId, userId);
            var removal = pull("ratings", eq("ratingId", old.ratingId()));
            var movie = mongo.collection("movies").updateOne(session, eq("_id", movieId), combine(removal,
                    inc("ratingSummary.count", -1),
                    inc("ratingSummary.sum", new Decimal128(old.score().negate()))));
            var user = mongo.collection("users").updateOne(session,
                    and(eq("_id", userId), eq("ratings.ratingId", old.ratingId())), removal);
            if (movie.getModifiedCount() != 1 || user.getModifiedCount() != 1) {
                throw new IllegalStateException("Rating " + old.ratingId() + " is missing a copy");
            }
            return null;
        });
    }

    private RatingResponse find(ClientSession session, int movieId, int userId) {
        MovieDocument movie = mongo.read(MovieDocument.class, mongo.collection("movies").find(session, eq("_id", movieId))
                .projection(Projections.elemMatch("ratings", eq("userId", userId))).first());
        if (movie == null) {
            throw notFound("Movie not found");
        }
        if (movie.ratings() == null || movie.ratings().isEmpty()) {
            throw notFound("Rating not found");
        }
        MovieDocument.Rating rating = movie.ratings().getFirst();
        return new RatingResponse(rating.ratingId(), movieId, rating.score(), MongoSupport.time(rating.createdAt()));
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
