package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.review.ReviewRequest;
import dk.kea.mandatorydb.dto.review.ReviewResponse;
import dk.kea.mandatorydb.repository.ReviewRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Validation and access rules for reviews. The active database supplies the ReviewRepository. */
@Service
public class ReviewService {
    private final ReviewRepository store;

    public ReviewService(ReviewRepository store) {
        this.store = store;
    }

    public ReviewResponse publishReview(int movieId, int userId, ReviewRequest request) {
        validate(request);
        return store.create(movieId, userId, normalizeTitle(request.title()), request.reviewText().trim(),
                Boolean.TRUE.equals(request.containsSpoilers()));
    }

    public List<ReviewResponse> getMovieReviews(final int movieId, final int page, final int size) {
        Pagination.of(page, size);
        return store.findByMovie(movieId, page, size);
    }

    public List<ReviewResponse> getMyReviews(final int userId, final int page, final int size) {
        Pagination.of(page, size);
        return store.findByUser(userId, page, size);
    }

    public ReviewResponse getReview(int reviewId) {
        return store.findById(reviewId);
    }

    public ReviewResponse updateReview(int reviewId, int userId, ReviewRequest request) {
        validate(request);
        return store.update(reviewId, userId, normalizeTitle(request.title()), request.reviewText().trim(),
                Boolean.TRUE.equals(request.containsSpoilers()));
    }

    public void deleteReview(int reviewId, int userId) {
        store.delete(reviewId, userId);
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
}
