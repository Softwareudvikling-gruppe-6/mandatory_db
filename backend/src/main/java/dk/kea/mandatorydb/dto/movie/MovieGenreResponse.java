package dk.kea.mandatorydb.dto.movie;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

public record MovieGenreResponse(
        @JsonProperty("movie_id") Integer movieId,
        String title,
        @JsonProperty("release_date") LocalDate releaseDate,
        String genre
) {
}
