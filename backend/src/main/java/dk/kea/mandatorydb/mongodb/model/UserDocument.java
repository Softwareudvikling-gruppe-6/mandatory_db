package dk.kea.mandatorydb.mongodb.model;

import io.swagger.v3.oas.annotations.media.Schema;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A document in "users". Watchlists are embedded because they are always read through their owner.
 * The user's ratings and reviews are copies of the ones on the movie, so "my ratings" and "my reviews"
 * are one read. Each copy references the movie by movieId.
 */
@Document(collection = "users")
public record UserDocument(
        @Id Integer userId,
        String username,
        String email,
        String passwordHash,
        String createdAt,
        Boolean isActive,
        String appRole,
        List<Watchlist> watchlists,
        List<Rating> ratings,
        List<Review> reviews) {

    public record Watchlist(Integer watchlistId, Integer userId, String name, String description, Boolean isPublic,
                            String createdAt, List<WatchlistMovie> movies) {
    }

    /** References the movie by ID. The title is read from "movies" so it is always current. */
    public record WatchlistMovie(Integer movieId, String addedAt) {
    }

    /** The user's copy of a rating. It references the movie. */
    public record Rating(Integer ratingId, Integer movieId,
                         @Schema(minimum = "1.0", maximum = "10.0") @Field(targetType = FieldType.DECIMAL128)
                         BigDecimal score, String createdAt) {
    }

    /** The user's copy of a review. It references the movie. */
    public record Review(Integer reviewId, Integer movieId, String title, String reviewText, String createdAt,
                         String updatedAt, Boolean containsSpoilers) {
    }
}
