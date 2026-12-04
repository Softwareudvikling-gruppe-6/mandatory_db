package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.repository.RatingRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RatingService {
    private final RatingRepository store;

    public RatingService(RatingRepository store) {
        this.store = store;
    }

    public RatingResponse createRating(int movieId, int userId, RatingRequest request) {
        return store.createRating(movieId, userId, validateScore(request));
    }

    public RatingResponse updateMyRating(int movieId, int userId, RatingRequest request) {
        return store.updateMyRating(movieId, userId, validateScore(request));
    }

    public RatingResponse getMyRating(int movieId, int userId) {
        return store.getMyRating(movieId, userId);
    }

    public void deleteMyRating(int movieId, int userId) {
        store.deleteMyRating(movieId, userId);
    }

    private static BigDecimal validateScore(RatingRequest request) {
        if (request == null || request.score() == null || request.score().compareTo(BigDecimal.ONE) < 0 || request.score().compareTo(BigDecimal.TEN) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score must be between 1.0 and 10.0");
        }
        try {
            return request.score().setScale(1, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score can have at most one decimal place", exception);
        }
    }

}
