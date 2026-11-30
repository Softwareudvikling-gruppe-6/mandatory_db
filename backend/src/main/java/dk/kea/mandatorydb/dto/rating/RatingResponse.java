package dk.kea.mandatorydb.dto.rating;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RatingResponse(Integer ratingId, Integer movieId, BigDecimal score, LocalDateTime createdAt) {
}
