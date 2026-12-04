package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

/** Validation and access rules for watchlists. The active database supplies the WatchlistRepository. */
@Service
public class WatchlistService {
    private final WatchlistRepository store;

    public WatchlistService(WatchlistRepository store) {
        this.store = store;
    }

    public void addMovie(int watchlistId, int movieId, int userId) {
        store.addMovie(watchlistId, movieId, userId);
    }

    public void removeMovie(int watchlistId, int movieId, int userId) {
        store.removeMovie(watchlistId, movieId, userId);
    }

    public WatchlistResponse createWatchlist(int userId, WatchlistRequest request) {
        String name = validateName(request);
        String description = normalizeDescription(request.description());
        validateDescription(description);
        return store.create(userId, name, description, Boolean.TRUE.equals(request.isPublic()));
    }

    public List<WatchlistResponse> getMyWatchlists(final int userId, final int page, final int size) {
        Pagination.of(page, size);
        return store.findByOwner(userId, page, size);
    }

    public WatchlistResponse getWatchlist(final int watchlistId, final Integer userId, final int page, final int size) {
        Pagination.of(page, size);
        return store.findVisible(watchlistId, userId, page, size);
    }

    public void deleteWatchlist(int watchlistId, int userId) {
        store.delete(watchlistId, userId);
    }

    public WatchlistResponse updateWatchlist(int watchlistId, int userId, WatchlistRequest request) {
        String name = validateName(request);
        String description = normalizeDescription(request.description());
        validateDescription(description);
        return store.update(watchlistId, userId, name, description, request.isPublic());
    }

    private static String validateName(WatchlistRequest request) {
        if (request == null || request.name() == null || request.name().trim().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Watchlist name cannot be blank");
        }
        String name = request.name().trim();
        if (name.length() > 100) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Watchlist name cannot exceed 100 characters");
        return name;
    }

    private static String normalizeDescription(String description) {
        return description == null || description.isBlank() ? null : description.trim();
    }

    private static void validateDescription(String description) {
        if (description != null && description.length() > 255) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Watchlist description cannot exceed 255 characters");
        }
    }
}
