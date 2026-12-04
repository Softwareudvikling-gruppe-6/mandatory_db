package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.dto.review.ReviewResponse;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.Review;
import dk.kea.mandatorydb.repository.ReviewRepository;
import dk.kea.mandatorydb.service.Pagination;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("mysql")
public class MySqlReviewRepository implements ReviewRepository {
    private final JpaReviewRepository reviewRepository;
    private final JpaMovieRepository movieRepository;
    private final EntityManager entityManager;

    public MySqlReviewRepository(JpaReviewRepository reviewRepository, JpaMovieRepository movieRepository,
                            EntityManager entityManager) {
        this.reviewRepository = reviewRepository;
        this.movieRepository = movieRepository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public ReviewResponse create(int movieId, int userId, String title, String reviewText, boolean containsSpoilers) {
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
        AppUser user = entityManager.getReference(AppUser.class, userId);
        try {
            return toResponse(reviewRepository.saveAndFlush(new Review(user, movie, title, reviewText, containsSpoilers)));
        } catch (DataIntegrityViolationException exception) {
            if (isReviewConflict(exception)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this movie", exception);
            }
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponse> findByMovie(int movieId, int page, int size) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        return reviewRepository.findByMovieMovieIdOrderByCreatedAtDescReviewIdDesc(movieId, Pagination.of(page, size))
                .stream().map(MySqlReviewRepository::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewResponse> findByUser(int userId, int page, int size) {
        return reviewRepository.findByUserUserIdOrderByCreatedAtDescReviewIdDesc(userId, Pagination.of(page, size))
                .stream().map(MySqlReviewRepository::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewResponse findById(int reviewId) {
        return reviewRepository.findById(reviewId).map(MySqlReviewRepository::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
    }

    @Override
    @Transactional
    public ReviewResponse update(int reviewId, int userId, String title, String reviewText, boolean containsSpoilers) {
        Review review = findOwnedReview(reviewId, userId);
        review.update(title, reviewText, containsSpoilers);
        return toResponse(reviewRepository.saveAndFlush(review));
    }

    @Override
    @Transactional
    public void delete(int reviewId, int userId) {
        reviewRepository.delete(findOwnedReview(reviewId, userId));
    }

    private Review findOwnedReview(int reviewId, int userId) {
        return reviewRepository.findByReviewIdAndUserUserId(reviewId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
    }

    private static boolean isReviewConflict(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains("uq_review_user_movie")) return true;
        }
        return false;
    }

    private static ReviewResponse toResponse(Review review) {
        return new ReviewResponse(review.getReviewId(), review.getMovie().getMovieId(), review.getUser().getUsername(),
                review.getTitle(), review.getReviewText(), review.getContainsSpoilers(), review.getCreatedAt(),
                review.getUpdatedAt());
    }
}
