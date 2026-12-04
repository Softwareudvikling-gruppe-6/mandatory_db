package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Review;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JpaReviewRepository extends JpaRepository<Review, Integer> {
    List<Review> findByMovieMovieIdOrderByCreatedAtDescReviewIdDesc(Integer movieId, Pageable pageable);

    List<Review> findByUserUserIdOrderByCreatedAtDescReviewIdDesc(Integer userId, Pageable pageable);

    Optional<Review> findByReviewIdAndUserUserId(Integer reviewId, Integer userId);
}
