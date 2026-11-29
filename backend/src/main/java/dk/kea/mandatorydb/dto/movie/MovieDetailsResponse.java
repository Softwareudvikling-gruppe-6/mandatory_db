package dk.kea.mandatorydb.dto.movie;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.time.LocalDate;

public record MovieDetailsResponse(
        @JsonProperty("movie_id") Integer movieId,
        String title,
        @JsonProperty("original_title") String originalTitle,
        String description,
        @JsonProperty("release_date") LocalDate releaseDate,
        @JsonProperty("runtime_minutes") Integer runtimeMinutes,
        @JsonProperty("age_rating") String ageRating,
        BigDecimal budget,
        BigDecimal revenue,
        @JsonProperty("average_rating") BigDecimal averageRating,
        @JsonProperty("number_of_ratings") Long numberOfRatings
) {
}
