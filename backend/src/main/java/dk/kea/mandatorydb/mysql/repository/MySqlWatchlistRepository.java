package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.dto.watchlist.WatchlistMovieResponse;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.mysql.model.AppUser;
import dk.kea.mandatorydb.mysql.model.Watchlist;
import dk.kea.mandatorydb.mysql.model.WatchlistMovie;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import dk.kea.mandatorydb.service.Pagination;
import jakarta.persistence.EntityManager;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("mysql")
public class MySqlWatchlistRepository implements WatchlistRepository {
    private final JpaWatchlistRepository watchlistRepository;
    private final JpaWatchlistMovieRepository watchlistMovieRepository;
    private final JpaMovieRepository movieRepository;
    private final EntityManager entityManager;

    public MySqlWatchlistRepository(JpaWatchlistRepository watchlistRepository, JpaWatchlistMovieRepository watchlistMovieRepository,
                               JpaMovieRepository movieRepository, EntityManager entityManager) {
        this.watchlistRepository = watchlistRepository;
        this.watchlistMovieRepository = watchlistMovieRepository;
        this.movieRepository = movieRepository;
        this.entityManager = entityManager;
    }

    @Override
    @Transactional
    public void addMovie(int watchlistId, int movieId, int userId) {
        requireOwnedWatchlist(watchlistId, userId);
        requireMovie(movieId);
        watchlistMovieRepository.addMembershipIfAbsent(watchlistId, movieId);
    }

    @Override
    @Transactional
    public void removeMovie(int watchlistId, int movieId, int userId) {
        requireOwnedWatchlist(watchlistId, userId);
        requireMovie(movieId);
        watchlistMovieRepository.deleteById(new WatchlistMovie.Id(watchlistId, movieId));
    }

    @Override
    @Transactional
    public WatchlistResponse create(int userId, String name, String description, boolean isPublic) {
        AppUser user = entityManager.getReference(AppUser.class, userId);
        try {
            return toResponse(watchlistRepository.saveAndFlush(new Watchlist(user, name, description, isPublic)), 0, 10);
        } catch (DataIntegrityViolationException exception) {
            if (isNameConflict(exception)) throw nameConflict(exception);
            throw exception;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<WatchlistResponse> findByOwner(int userId, int page, int size) {
        return watchlistRepository.findByUserUserIdOrderByCreatedAtDescWatchlistIdDesc(userId, Pagination.of(page, size))
                .stream().map(watchlist -> toResponse(watchlist, 0, 10)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public WatchlistResponse findVisible(int watchlistId, Integer viewerId, int page, int size) {
        Watchlist watchlist = watchlistRepository.findById(watchlistId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found"));
        if (!Boolean.TRUE.equals(watchlist.getIsPublic())
                && (viewerId == null || !watchlist.getUser().getUserId().equals(viewerId))) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found");
        }
        return toResponse(watchlist, page, size);
    }

    @Override
    @Transactional
    public void delete(int watchlistId, int userId) {
        watchlistRepository.delete(findOwned(watchlistId, userId));
    }

    @Override
    @Transactional
    public WatchlistResponse update(int watchlistId, int userId, String name, String description, Boolean isPublic) {
        Watchlist watchlist = findOwned(watchlistId, userId);
        watchlist.update(name, description, isPublic);
        try {
            return toResponse(watchlistRepository.saveAndFlush(watchlist), 0, 10);
        } catch (DataIntegrityViolationException exception) {
            if (isNameConflict(exception)) throw nameConflict(exception);
            throw exception;
        }
    }

    private Watchlist findOwned(int watchlistId, int userId) {
        return watchlistRepository.findByWatchlistIdAndUserUserId(watchlistId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Watchlist not found"));
    }

    private void requireOwnedWatchlist(int watchlistId, int userId) {
        findOwned(watchlistId, userId);
    }

    private void requireMovie(int movieId) {
        if (!movieRepository.existsById(movieId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
    }

    private WatchlistResponse toResponse(final Watchlist watchlist, final int page, final int size) {
        List<WatchlistMovieResponse> movies = watchlistMovieRepository
                .findMovieSummariesByWatchlistId(watchlist.getWatchlistId(), Pagination.of(page, size)).stream()
                .map(movie -> new WatchlistMovieResponse(movie.getMovieId(), movie.getTitle())).toList();
        return new WatchlistResponse(watchlist.getWatchlistId(), watchlist.getName(), watchlist.getDescription(),
                watchlist.getIsPublic(), watchlist.getCreatedAt(), movies);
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
