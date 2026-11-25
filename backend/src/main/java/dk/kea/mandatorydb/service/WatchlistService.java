package dk.kea.mandatorydb.service;

import dk.kea.mandatorydb.dto.watchlist.WatchlistMovieResponse;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.mysql.model.Watchlist;
import dk.kea.mandatorydb.repository.WatchlistMovieRepository;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import jakarta.persistence.EntityManager;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@Profile("mysql")
public class WatchlistService {
    private final WatchlistRepository watchlistRepository;
    private final WatchlistMovieRepository watchlistMovieRepository;
    private final JpaMovieRepository movieRepository;
    private final EntityManager entityManager;

    public WatchlistService(WatchlistRepository watchlistRepository, WatchlistMovieRepository watchlistMovieRepository, JpaMovieRepository movieRepository, EntityManager entityManager) {
        this.watchlistRepository = watchlistRepository;
        this.watchlistMovieRepository = watchlistMovieRepository;
        this.movieRepository = movieRepository;
        this.entityManager = entityManager;
    }

    @Transactional
    public void addMovie(int watchlistId, int movieId, int userId) {
        requireOwnedWatchlist(watchlistId, userId);
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        watchlistMovieRepository.addMembershipIfAbsent(watchlistId, movieId);
    }

    @Transactional
    public void removeMovie(int watchlistId, int movieId, int userId) {
        requireOwnedWatchlist(watchlistId, userId);
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
        watchlistMovieRepository.deleteById(new dk.kea.mandatorydb.mysql.model.WatchlistMovie.Id(watchlistId, movieId));
    }

    private void requireOwnedWatchlist(int watchlistId, int userId) {
        if (watchlistRepository.findByWatchlistIdAndUserUserId(watchlistId, userId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found");
        }
    }

    @Transactional
    public WatchlistResponse createWatchlist(int userId, WatchlistRequest request) {
        String name = validateName(request);
        String description = normalizeDescription(request.description());
        validateDescription(description);
        AppUser user = entityManager.getReference(AppUser.class, userId);
        try {
            return toResponse(watchlistRepository.saveAndFlush(new Watchlist(user, name, description,
                    Boolean.TRUE.equals(request.isPublic()))));
        } catch (DataIntegrityViolationException exception) {
            if (isNameConflict(exception)) throw nameConflict(exception);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public List<WatchlistResponse> getMyWatchlists(final int userId, final int page, final int size) {
        return watchlistRepository.findByUserUserIdOrderByCreatedAtDescWatchlistIdDesc(userId, Pagination.of(page, size)).stream()
                .map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public WatchlistResponse getWatchlist(final int watchlistId, final Integer userId, final int page, final int size) {
        Watchlist watchlist = watchlistRepository.findById(watchlistId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found"));
        if (!Boolean.TRUE.equals(watchlist.getIsPublic())
                && (userId == null || !watchlist.getUser().getUserId().equals(userId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found");
        }
        return toResponse(watchlist, page, size);
    }

    @Transactional
    public void deleteWatchlist(int watchlistId, int userId) {
        Watchlist watchlist = watchlistRepository.findByWatchlistIdAndUserUserId(watchlistId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found"));
        watchlistRepository.delete(watchlist);
    }

    @Transactional
    public WatchlistResponse updateWatchlist(int watchlistId, int userId, WatchlistRequest request) {
        String name = validateName(request);
        String description = normalizeDescription(request.description());
        validateDescription(description);
        Watchlist watchlist = watchlistRepository.findByWatchlistIdAndUserUserId(watchlistId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found"));
        watchlist.update(name, description, request.isPublic());
        try {
            return toResponse(watchlistRepository.saveAndFlush(watchlist));
        } catch (DataIntegrityViolationException exception) {
            if (isNameConflict(exception)) throw nameConflict(exception);
            throw exception;
        }
    }

    private WatchlistResponse toResponse(final Watchlist watchlist) {
        return toResponse(watchlist, 0, 10);
    }

    private WatchlistResponse toResponse(final Watchlist watchlist, final int page, final int size) {
        List<WatchlistMovieResponse> movies = watchlistMovieRepository
                .findMovieSummariesByWatchlistId(watchlist.getWatchlistId(), Pagination.of(page, size)).stream()
                .map(movie -> new WatchlistMovieResponse(movie.getMovieId(), movie.getTitle())).toList();
        return new WatchlistResponse(watchlist.getWatchlistId(), watchlist.getName(), watchlist.getDescription(),
                watchlist.getIsPublic(), watchlist.getCreatedAt(), movies);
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

    private static boolean isNameConflict(Throwable exception) {
        for (Throwable cause = exception; cause != null; cause = cause.getCause()) {
            if (cause.getMessage() != null && cause.getMessage().contains("uq_watchlist_user_name")) return true;
        }
        return false;
    }

    private static ResponseStatusException nameConflict(Throwable cause) {
        return new ResponseStatusException(HttpStatus.CONFLICT, "A watchlist with this name already exists", cause);
    }
}
