package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.model.Review;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ReviewRepository extends JpaRepository<Review, Integer> {
    List<Review> findByMovieMovieIdOrderByCreatedAtDesc(Integer movieId);

    List<Review> findByUserUserIdOrderByCreatedAtDesc(Integer userId);

    Optional<Review> findByReviewIdAndUserUserId(Integer reviewId, Integer userId);
}
