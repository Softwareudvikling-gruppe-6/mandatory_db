package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mysql.model.WatchlistMovie;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface JpaWatchlistMovieRepository extends JpaRepository<WatchlistMovie, WatchlistMovie.Id> {
    interface MovieSummary {
        Integer getMovieId();
        String getTitle();
    }

    @Query("select m.movieId as movieId, m.title as title from WatchlistMovie wm join wm.movie m where wm.watchlist.watchlistId = :watchlistId order by m.title, m.movieId")
    List<MovieSummary> findMovieSummariesByWatchlistId(@Param("watchlistId") Integer watchlistId, Pageable pageable);

    @Modifying
    @Query(value = "INSERT INTO WatchlistMovie (watchlist_id, movie_id) VALUES (:watchlistId, :movieId) ON DUPLICATE KEY UPDATE movie_id = VALUES(movie_id)", nativeQuery = true)
    int addMembershipIfAbsent(@Param("watchlistId") Integer watchlistId, @Param("movieId") Integer movieId);
}
