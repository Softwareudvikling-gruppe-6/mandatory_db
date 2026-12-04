package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.Watchlist;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface JpaWatchlistRepository extends JpaRepository<Watchlist, Integer> {
    List<Watchlist> findByUserUserIdOrderByCreatedAtDescWatchlistIdDesc(Integer userId, Pageable pageable);

    Optional<Watchlist> findByWatchlistIdAndUserUserId(Integer watchlistId, Integer userId);
}
