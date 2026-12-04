package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Rating;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface JpaRatingRepository extends JpaRepository<Rating, Integer> {
    Optional<Rating> findByUserUserIdAndMovieMovieId(Integer userId, Integer movieId);
}
