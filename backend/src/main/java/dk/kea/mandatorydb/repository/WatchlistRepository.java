package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import java.util.List;

/**
 * Implementations throw 404 for a missing list, the list of another user and a private list seen by
 * someone else, and 409 for a name the owner already uses.
 */
public interface WatchlistRepository {
    WatchlistResponse create(int userId, String name, String description, boolean isPublic);

    List<WatchlistResponse> findByOwner(int userId, int page, int size);

    WatchlistResponse findVisible(int watchlistId, Integer viewerId, int page, int size);

    WatchlistResponse update(int watchlistId, int userId, String name, String description, Boolean isPublic);

    void delete(int watchlistId, int userId);

    void addMovie(int watchlistId, int movieId, int userId);

    void removeMovie(int watchlistId, int movieId, int userId);
}
