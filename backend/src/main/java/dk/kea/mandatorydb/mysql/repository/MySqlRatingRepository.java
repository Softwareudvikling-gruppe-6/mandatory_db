package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.repository.RatingRepository;

import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.Rating;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

@Service
@Profile("mysql")
public class MySqlRatingRepository implements RatingRepository {
    private final JpaRatingRepository ratingRepository;
    private final JpaMovieRepository movieRepository;
    private final EntityManager entityManager;

    public MySqlRatingRepository(JpaRatingRepository ratingRepository, JpaMovieRepository movieRepository, EntityManager entityManager) {
        this.ratingRepository = ratingRepository;
        this.movieRepository = movieRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public RatingResponse createRating(int movieId, int userId, BigDecimal score) {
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
        return ratingRepository.findByUserUserIdAndMovieMovieId(userId, movieId).map(MySqlRatingRepository::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Rating not found"));
    }

    @Transactional
    public RatingResponse updateMyRating(int movieId, int userId, BigDecimal score) {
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
