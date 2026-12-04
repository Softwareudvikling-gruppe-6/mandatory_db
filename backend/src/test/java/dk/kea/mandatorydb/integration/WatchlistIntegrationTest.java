package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.dto.auth.RegisterRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistRequest;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.AuthService;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.WatchlistService;
import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles({"demo-auth", "mysql"})
@Transactional
@EnabledIfEnvironmentVariable(
        named = "RUN_DB_INTEGRATION_TESTS",
        matches = "true"
)
class WatchlistIntegrationTest {

    @Autowired
    WatchlistService service;

    @Autowired
    MovieService movieService;

    @Autowired
    AuthService authService;

    @Autowired
    UserRepository authRepository;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    EntityManager entityManager;

    private int userId;
    private int secondUserId;
    private int movieId;
    private int secondMovieId;

    @BeforeEach
    void setup() {
        userId = createUser();
        secondUserId = createUser();

        movieId = createMovie("IT Watchlist A ");
        secondMovieId = createMovie("IT Watchlist B ");
    }

    private int createUser() {
        String username = "it-" + UUID.randomUUID();
        String email = username + "@example.test";

        authService.register(new RegisterRequest(
                username,
                email,
                "IntegrationPassword123"
        ));

        return authRepository.findActiveByEmail(email)
                .orElseThrow()
                .userId();
    }

    private int createMovie(String prefix) {
        return movieService.createMovie(
                new MovieRequest(
                        prefix + UUID.randomUUID(),
                        "Integration test movie",
                        LocalDate.of(2020, 1, 1),
                        120
                )
        ).movieId();
    }

    private WatchlistResponse createWatchlist(boolean isPublic) {
        return service.createWatchlist(
                userId,
                new WatchlistRequest(
                        "Favorite movies",
                        "Integration test watchlist",
                        isPublic
                )
        );
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    @Test
    void createWatchlistPersistsInDatabase() {
        var created = createWatchlist(false);

        assertThat(created.watchlistId()).isPositive();
        assertThat(created.name()).isEqualTo("Favorite movies");
        assertThat(created.description())
                .isEqualTo("Integration test watchlist");
        assertThat(created.isPublic()).isFalse();
        assertThat(created.movies()).isEmpty();

        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM Watchlist
                WHERE watchlist_id = ? AND user_id = ?
                """,
                Integer.class,
                created.watchlistId(),
                userId
        )).isEqualTo(1);
    }

    @Test
    void ownerCanReadPrivateWatchlist() {
        var created = createWatchlist(false);

        flushAndClear();

        var persisted = service.getWatchlist(
                created.watchlistId(),
                userId,
                0,
                10
        );

        assertThat(persisted.watchlistId())
                .isEqualTo(created.watchlistId());
        assertThat(persisted.name()).isEqualTo(created.name());
        assertThat(persisted.isPublic()).isFalse();
        assertThat(persisted.createdAt()).isNotNull();
    }

    @Test
    void updateWatchlistPersistsChanges() {
        var created = createWatchlist(false);

        service.updateWatchlist(
                created.watchlistId(),
                userId,
                new WatchlistRequest(
                        "Updated watchlist",
                        "Updated description",
                        true
                )
        );

        flushAndClear();

        var persisted = service.getWatchlist(
                created.watchlistId(),
                userId,
                0,
                10
        );

        assertThat(persisted.name())
                .isEqualTo("Updated watchlist");

        assertThat(persisted.description())
                .isEqualTo("Updated description");

        assertThat(persisted.isPublic()).isTrue();
    }

    @Test
    void deleteWatchlistRemovesPersistedRecord() {
        var created = createWatchlist(false);

        service.deleteWatchlist(
                created.watchlistId(),
                userId
        );

        flushAndClear();

        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM Watchlist
                WHERE watchlist_id = ?
                """,
                Integer.class,
                created.watchlistId()
        )).isZero();

        assertStatus(
                () -> service.getWatchlist(
                        created.watchlistId(), userId, 0, 10
                ),
                404
        );
    }

    @Test
    void addMoviePersistsWatchlistMembership() {
        var created = createWatchlist(false);

        service.addMovie(
                created.watchlistId(),
                movieId,
                userId
        );

        flushAndClear();

        assertThat(countMembership(
                created.watchlistId(), movieId
        )).isEqualTo(1);

        var persisted = service.getWatchlist(
                created.watchlistId(),
                userId,
                0,
                10
        );

        assertThat(persisted.movies())
                .hasSize(1)
                .anySatisfy(movie ->
                        assertThat(movie.movieId())
                                .isEqualTo(movieId)
                );
    }

    @Test
    void addingSameMovieTwiceDoesNotCreateDuplicate() {
        var created = createWatchlist(false);

        service.addMovie(
                created.watchlistId(), movieId, userId
        );

        service.addMovie(
                created.watchlistId(), movieId, userId
        );

        flushAndClear();

        assertThat(countMembership(
                created.watchlistId(), movieId
        )).isEqualTo(1);
    }

    @Test
    void removeMovieDeletesWatchlistMembership() {
        var created = createWatchlist(false);

        service.addMovie(
                created.watchlistId(), movieId, userId
        );

        assertThat(countMembership(
                created.watchlistId(), movieId
        )).isEqualTo(1);

        service.removeMovie(
                created.watchlistId(), movieId, userId
        );

        flushAndClear();

        assertThat(countMembership(
                created.watchlistId(), movieId
        )).isZero();

        assertThat(service.getWatchlist(
                created.watchlistId(), userId, 0, 10
        ).movies()).isEmpty();
    }

    @Test
    void deletingWatchlistCascadesMemberships() {
        var created = createWatchlist(false);

        service.addMovie(
                created.watchlistId(), movieId, userId
        );

        service.addMovie(
                created.watchlistId(), secondMovieId, userId
        );

        assertThat(countMembership(
                created.watchlistId(), movieId
        )).isEqualTo(1);

        assertThat(countMembership(
                created.watchlistId(), secondMovieId
        )).isEqualTo(1);

        service.deleteWatchlist(
                created.watchlistId(), userId
        );

        flushAndClear();

        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM WatchlistMovie
                WHERE watchlist_id = ?
                """,
                Integer.class,
                created.watchlistId()
        )).isZero();

        assertThat(jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM Movie
                WHERE movie_id IN (?, ?)
                """,
                Integer.class,
                movieId,
                secondMovieId
        )).isEqualTo(2);
    }

    @Test
    void privateWatchlistCannotBeReadByAnotherUser() {
        var created = createWatchlist(false);

        assertStatus(
                () -> service.getWatchlist(
                        created.watchlistId(),
                        secondUserId,
                        0,
                        10
                ),
                404
        );
    }

    @Test
    void privateWatchlistCannotBeReadAnonymously() {
        var created = createWatchlist(false);

        assertStatus(
                () -> service.getWatchlist(
                        created.watchlistId(),
                        null,
                        0,
                        10
                ),
                404
        );
    }

    @Test
    void publicWatchlistCanBeReadByAnotherUser() {
        var created = createWatchlist(true);

        flushAndClear();

        var response = service.getWatchlist(
                created.watchlistId(),
                secondUserId,
                0,
                10
        );

        assertThat(response.watchlistId())
                .isEqualTo(created.watchlistId());

        assertThat(response.isPublic()).isTrue();
    }

    @Test
    void publicWatchlistCanBeReadAnonymously() {
        var created = createWatchlist(true);

        flushAndClear();

        var response = service.getWatchlist(
                created.watchlistId(),
                null,
                0,
                10
        );

        assertThat(response.watchlistId())
                .isEqualTo(created.watchlistId());

        assertThat(response.isPublic()).isTrue();
    }

    @Test
    void anotherUserCannotUpdateWatchlist() {
        var created = createWatchlist(true);

        assertStatus(
                () -> service.updateWatchlist(
                        created.watchlistId(),
                        secondUserId,
                        new WatchlistRequest(
                                "Unauthorized update",
                                "Modified description",
                                true
                        )
                ),
                404
        );
    }

    @Test
    void anotherUserCannotDeleteWatchlist() {
        var created = createWatchlist(true);

        assertStatus(
                () -> service.deleteWatchlist(
                        created.watchlistId(),
                        secondUserId
                ),
                404
        );
    }

    @Test
    void anotherUserCannotAddMovieToWatchlist() {
        var created = createWatchlist(true);

        assertStatus(
                () -> service.addMovie(
                        created.watchlistId(),
                        movieId,
                        secondUserId
                ),
                404
        );
    }

    @Test
    void anotherUserCannotRemoveMovieFromWatchlist() {
        var created = createWatchlist(true);

        service.addMovie(
                created.watchlistId(),
                movieId,
                userId
        );

        assertStatus(
                () -> service.removeMovie(
                        created.watchlistId(),
                        movieId,
                        secondUserId
                ),
                404
        );
    }

    @Test
    void duplicateWatchlistNameReturnsConflict() {
        createWatchlist(false);

        assertStatus(
                () -> createWatchlist(false),
                409
        );
    }

    @Test
    void differentUsersCanHaveSameWatchlistName() {
        var first = createWatchlist(false);

        var second = service.createWatchlist(
                secondUserId,
                new WatchlistRequest(
                        first.name(),
                        "Another user's watchlist",
                        false
                )
        );

        assertThat(second.name()).isEqualTo(first.name());

        assertThat(second.watchlistId())
                .isNotEqualTo(first.watchlistId());
    }

    @Test
    void blankWatchlistNameReturnsBadRequest() {
        assertStatus(
                () -> service.createWatchlist(
                        userId,
                        new WatchlistRequest(
                                "   ",
                                "Description",
                                false
                        )
                ),
                400
        );
    }

    @Test
    void maximumNameLengthIsAccepted() {
        var response = service.createWatchlist(
                userId,
                new WatchlistRequest(
                        "a".repeat(100),
                        "Description",
                        false
                )
        );

        assertThat(response.name()).hasSize(100);
    }

    @Test
    void nameAboveMaximumLengthReturnsBadRequest() {
        assertStatus(
                () -> service.createWatchlist(
                        userId,
                        new WatchlistRequest(
                                "a".repeat(101),
                                "Description",
                                false
                        )
                ),
                400
        );
    }

    @Test
    void maximumDescriptionLengthIsAccepted() {
        var response = service.createWatchlist(
                userId,
                new WatchlistRequest(
                        "Watchlist",
                        "a".repeat(255),
                        false
                )
        );

        assertThat(response.description()).hasSize(255);
    }

    @Test
    void descriptionAboveMaximumLengthReturnsBadRequest() {
        assertStatus(
                () -> service.createWatchlist(
                        userId,
                        new WatchlistRequest(
                                "Watchlist",
                                "a".repeat(256),
                                false
                        )
                ),
                400
        );
    }

    @Test
    void blankDescriptionIsPersistedAsNull() {
        var created = service.createWatchlist(
                userId,
                new WatchlistRequest(
                        "Watchlist without description",
                        "   ",
                        false
                )
        );

        assertThat(created.description()).isNull();

        assertThat(jdbc.queryForObject(
                """
                SELECT description
                FROM Watchlist
                WHERE watchlist_id = ?
                """,
                String.class,
                created.watchlistId()
        )).isNull();
    }

    @Test
    void addingNonExistingMovieReturnsNotFound() {
        var created = createWatchlist(false);

        assertStatus(
                () -> service.addMovie(
                        created.watchlistId(),
                        Integer.MAX_VALUE,
                        userId
                ),
                404
        );
    }

    @Test
    void nonExistingWatchlistReturnsNotFound() {
        assertStatus(
                () -> service.getWatchlist(
                        Integer.MAX_VALUE,
                        userId,
                        0,
                        10
                ),
                404
        );
    }

    @Test
    void myWatchlistsOnlyReturnsCurrentUsersWatchlists() {
        var own = createWatchlist(false);

        service.createWatchlist(
                secondUserId,
                new WatchlistRequest(
                        "Another watchlist",
                        "Another user's watchlist",
                        true
                )
        );

        flushAndClear();

        var watchlists = service.getMyWatchlists(
                userId, 0, 10
        );

        assertThat(watchlists)
                .extracting(WatchlistResponse::watchlistId)
                .containsExactly(own.watchlistId());
    }

    @Test
    void myWatchlistsSupportsPagination() {
        var first = createWatchlist(false);

        var second = service.createWatchlist(
                userId,
                new WatchlistRequest(
                        "Second watchlist",
                        "Description",
                        false
                )
        );

        flushAndClear();

        var firstPage = service.getMyWatchlists(
                userId, 0, 1
        );

        var secondPage = service.getMyWatchlists(
                userId, 1, 1
        );

        assertThat(firstPage)
                .extracting(WatchlistResponse::watchlistId)
                .containsExactly(second.watchlistId());

        assertThat(secondPage)
                .extracting(WatchlistResponse::watchlistId)
                .containsExactly(first.watchlistId());

        assertThat(service.getMyWatchlists(userId, 2, 1))
                .isEmpty();
    }

    @Test
    void watchlistMoviesSupportPagination() {
        var created = createWatchlist(false);

        service.addMovie(
                created.watchlistId(), movieId, userId
        );

        service.addMovie(
                created.watchlistId(), secondMovieId, userId
        );

        flushAndClear();

        var firstPage = service.getWatchlist(
                created.watchlistId(), userId, 0, 1
        );

        var secondPage = service.getWatchlist(
                created.watchlistId(), userId, 1, 1
        );

        assertThat(firstPage.movies()).hasSize(1);

        assertThat(secondPage.movies()).hasSize(1);

        assertThat(firstPage.movies().getFirst().movieId())
                .isEqualTo(movieId);

        assertThat(secondPage.movies().getFirst().movieId())
                .isEqualTo(secondMovieId);

        assertThat(service.getWatchlist(
                created.watchlistId(), userId, 2, 1
        ).movies()).isEmpty();
    }

    @Test
    void invalidPaginationReturnsBadRequest() {
        assertStatus(
                () -> service.getMyWatchlists(
                        userId, -1, 10
                ),
                400
        );
    }

    private int countMembership(int watchlistId, int id) {
        return jdbc.queryForObject(
                """
                SELECT COUNT(*)
                FROM WatchlistMovie
                WHERE watchlist_id = ? AND movie_id = ?
                """,
                Integer.class,
                watchlistId,
                id
        );
    }

    private void assertStatus(Runnable action, int status) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(
                        ResponseStatusException.class,
                        exception -> assertThat(
                                exception.getStatusCode().value()
                        ).isEqualTo(status)
                );
    }
}