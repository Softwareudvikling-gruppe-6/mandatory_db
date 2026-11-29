package dk.kea.mandatorydb.dto.rating;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record MovieRatingResponse(
        @JsonProperty("movie_id") Integer movieId,
        String title,
        @JsonProperty("average_rating") BigDecimal averageRating,
        @JsonProperty("number_of_ratings") Long numberOfRatings
) {
}
