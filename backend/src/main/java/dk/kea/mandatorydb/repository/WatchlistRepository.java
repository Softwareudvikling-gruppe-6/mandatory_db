package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.model.Watchlist;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface WatchlistRepository extends JpaRepository<Watchlist, Integer> {
    List<Watchlist> findByUserUserIdOrderByCreatedAtDesc(Integer userId);

    Optional<Watchlist> findByWatchlistIdAndUserUserId(Integer watchlistId, Integer userId);
}
