package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.rating.RatingResponse;
import java.math.BigDecimal;

public interface RatingRepository {
    RatingResponse createRating(int movieId, int userId, BigDecimal score);
    RatingResponse getMyRating(int movieId, int userId);
    RatingResponse updateMyRating(int movieId, int userId, BigDecimal score);
    void deleteMyRating(int movieId, int userId);
}
