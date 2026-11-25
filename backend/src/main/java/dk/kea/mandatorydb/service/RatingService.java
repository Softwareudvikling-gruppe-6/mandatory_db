package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.Rating;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.repository.RatingRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@Profile("mysql")
public class RatingService {
    private static final BigDecimal MIN_SCORE = BigDecimal.ONE;
    private static final BigDecimal MAX_SCORE = BigDecimal.TEN;

    private final RatingRepository ratingRepository;
    private final JpaMovieRepository movieRepository;
    private final EntityManager entityManager;

    public RatingService(RatingRepository ratingRepository, JpaMovieRepository movieRepository, EntityManager entityManager) {
        this.ratingRepository = ratingRepository;
        this.movieRepository = movieRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public RatingResponse createRating(int movieId, int userId, RatingRequest request) {
        BigDecimal score = validateScore(request);
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
        AppUser user = entityManager.getReference(AppUser.class, userId);
        try {
            return toResponse(ratingRepository.saveAndFlush(new Rating(user, movie, score)));
        } catch (DataIntegrityViolationException exception) {
            if (isRatingConflict(exception)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already rated this movie", exception);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public RatingResponse getMyRating(int movieId, int userId) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        return ratingRepository.findByUserUserIdAndMovieMovieId(userId, movieId).map(RatingService::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rating not found"));
    }

    @Transactional
    public RatingResponse updateMyRating(int movieId, int userId, RatingRequest request) {
        BigDecimal score = validateScore(request);
        Rating rating = findMyRating(movieId, userId);
        rating.updateScore(score);
        return toResponse(ratingRepository.saveAndFlush(rating));
    }

    @Transactional
    public void deleteMyRating(int movieId, int userId) {
        ratingRepository.delete(findMyRating(movieId, userId));
    }

    private Rating findMyRating(int movieId, int userId) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        return ratingRepository.findByUserUserIdAndMovieMovieId(userId, movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rating not found"));
    }

    private static BigDecimal validateScore(RatingRequest request) {
        if (request == null || request.score() == null || request.score().compareTo(MIN_SCORE) < 0 || request.score().compareTo(MAX_SCORE) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score must be between 1.0 and 10.0");
        }
        try {
            return request.score().setScale(1, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Score can have at most one decimal place", exception);
        }
    }

    private static boolean isRatingConflict(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains("uq_rating_user_movie")) return true;
        }
        return false;
    }

    private static RatingResponse toResponse(Rating rating) {
        return new RatingResponse(rating.getRatingId(), rating.getMovie().getMovieId(), rating.getScore(), rating.getCreatedAt());
    }
}
