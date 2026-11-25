package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.review.ReviewRequest;
import dk.kea.mandatorydb.dto.review.ReviewResponse;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Movie;
import dk.kea.mandatorydb.mysql.model.Review;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.repository.ReviewRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Profile("mysql")
public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final JpaMovieRepository movieRepository;
    private final EntityManager entityManager;

    public ReviewService(ReviewRepository reviewRepository, JpaMovieRepository movieRepository, EntityManager entityManager) {
        this.reviewRepository = reviewRepository;
        this.movieRepository = movieRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public ReviewResponse publishReview(int movieId, int userId, ReviewRequest request) {
        validate(request);
        Movie movie = movieRepository.findById(movieId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found"));
        AppUser user = entityManager.getReference(AppUser.class, userId);
        Review review = new Review(user, movie, normalizeTitle(request.title()), request.reviewText().trim(),
                Boolean.TRUE.equals(request.containsSpoilers()));
        try {
            return toResponse(reviewRepository.saveAndFlush(review));
        } catch (DataIntegrityViolationException exception) {
            if (isReviewConflict(exception)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this movie", exception);
            }
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getMovieReviews(final int movieId, final int page, final int size) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        return reviewRepository.findByMovieMovieIdOrderByCreatedAtDescReviewIdDesc(movieId, Pagination.of(page, size)).stream()
                .map(ReviewService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> getMyReviews(final int userId, final int page, final int size) {
        return reviewRepository.findByUserUserIdOrderByCreatedAtDescReviewIdDesc(userId, Pagination.of(page, size)).stream()
                .map(ReviewService::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ReviewResponse getReview(int reviewId) {
        return reviewRepository.findById(reviewId).map(ReviewService::toResponse)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
    }

    @Transactional
    public ReviewResponse updateReview(int reviewId, int userId, ReviewRequest request) {
        validate(request);
        Review review = findOwnedReview(reviewId, userId);
        review.update(normalizeTitle(request.title()), request.reviewText().trim(),
                Boolean.TRUE.equals(request.containsSpoilers()));
        return toResponse(reviewRepository.saveAndFlush(review));
    }

    @Transactional
    public void deleteReview(int reviewId, int userId) {
        reviewRepository.delete(findOwnedReview(reviewId, userId));
    }

    private Review findOwnedReview(int reviewId, int userId) {
        return reviewRepository.findByReviewIdAndUserUserId(reviewId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Review not found"));
    }

    private static void validate(ReviewRequest request) {
        if (request == null || request.reviewText() == null || request.reviewText().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review text cannot be blank");
        }
        if (request.title() != null && request.title().length() > 150) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Review title cannot exceed 150 characters");
        }
    }

    private static String normalizeTitle(String title) {
        return title == null || title.isBlank() ? null : title.trim();
    }

    private static boolean isReviewConflict(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains("uq_review_user_movie")) return true;
        }
        return false;
    }

    private static ReviewResponse toResponse(Review review) {
        return new ReviewResponse(review.getReviewId(), review.getMovie().getMovieId(), review.getUser().getUsername(),
                review.getTitle(), review.getReviewText(), review.getContainsSpoilers(), review.getCreatedAt(), review.getUpdatedAt());
    }
}
