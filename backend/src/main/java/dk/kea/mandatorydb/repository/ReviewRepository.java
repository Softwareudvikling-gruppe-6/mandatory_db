package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.review.ReviewResponse;
import java.util.List;

/**
 * Implementations throw 404 for a missing movie or review and for the review of another user, and 409
 * for a second review of the same movie by the same user.
 */
public interface ReviewRepository {
    ReviewResponse create(int movieId, int userId, String title, String reviewText, boolean containsSpoilers);

    List<ReviewResponse> findByMovie(int movieId, int page, int size);

    List<ReviewResponse> findByUser(int userId, int page, int size);

    ReviewResponse findById(int reviewId);

    ReviewResponse update(int reviewId, int userId, String title, String reviewText, boolean containsSpoilers);

    void delete(int reviewId, int userId);
}
