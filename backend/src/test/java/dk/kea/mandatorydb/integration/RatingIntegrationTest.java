package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.dto.auth.RegisterRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.rating.RatingRequest;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.AuthService;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.RatingService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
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
class RatingIntegrationTest {

    @Autowired
    RatingService service;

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

    private int movieId;
    private int userId;
    private int secondUserId;

    @BeforeEach
    void setup() {
        movieId = movieService.createMovie(
                new MovieRequest(
                        "IT Rating " + UUID.randomUUID(),
                        "Integration test movie",
                        LocalDate.of(2020, 1, 1),
                        120
                )
        ).movieId();

        userId = createUser();
        secondUserId = createUser();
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

    private RatingRequest rating(String score) {
        return new RatingRequest(new BigDecimal(score));
    }

    @Test
    void createRatingPersistsInDatabase() {
        var response = service.createRating(
                movieId, userId, rating("8.5")
        );

        assertThat(response.ratingId()).isPositive();
        assertThat(response.movieId()).isEqualTo(movieId);
        assertThat(response.score()).isEqualByComparingTo("8.5");

        assertThat(jdbc.queryForObject(
                "SELECT score FROM Rating WHERE rating_id = ?",
                BigDecimal.class,
                response.ratingId()
        )).isEqualByComparingTo("8.5");
    }

    @Test
    void getMyRatingReturnsPersistedRating() {
        var created = service.createRating(
                movieId, userId, rating("7.5")
        );

        entityManager.clear();

        var response = service.getMyRating(movieId, userId);

        assertThat(response.ratingId())
                .isEqualTo(created.ratingId());

        assertThat(response.score())
                .isEqualByComparingTo("7.5");
    }

    @Test
    void updateRatingChangesPersistedScore() {
        service.createRating(movieId, userId, rating("6.0"));

        var updated = service.updateMyRating(
                movieId, userId, rating("9.0")
        );

        entityManager.flush();
        entityManager.clear();

        assertThat(updated.score()).isEqualByComparingTo("9.0");

        assertThat(service.getMyRating(movieId, userId).score())
                .isEqualByComparingTo("9.0");

        assertThat(jdbc.queryForObject(
                "SELECT score FROM Rating "
                        + "WHERE movie_id = ? AND user_id = ?",
                BigDecimal.class,
                movieId,
                userId
        )).isEqualByComparingTo("9.0");
    }

    @Test
    void deleteRatingRemovesPersistedRecord() {
        service.createRating(movieId, userId, rating("8.0"));

        service.deleteMyRating(movieId, userId);

        entityManager.flush();
        entityManager.clear();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM Rating "
                        + "WHERE movie_id = ? AND user_id = ?",
                Integer.class,
                movieId,
                userId
        )).isZero();

        assertStatus(
                () -> service.getMyRating(movieId, userId),
                404
        );
    }

    @Test
    void duplicateRatingReturnsConflict() {
        service.createRating(movieId, userId, rating("8.0"));

        assertStatus(
                () -> service.createRating(
                        movieId, userId, rating("9.0")
                ),
                409
        );
    }

    @Test
    void ratingBelowMinimumReturnsBadRequest() {
        assertStatus(
                () -> service.createRating(
                        movieId, userId, rating("0.9")
                ),
                400
        );
    }

    @Test
    void ratingAboveMaximumReturnsBadRequest() {
        assertStatus(
                () -> service.createRating(
                        movieId, userId, rating("10.1")
                ),
                400
        );
    }

    @Test
    void ratingWithTooManyDecimalsReturnsBadRequest() {
        assertStatus(
                () -> service.createRating(
                        movieId, userId, rating("8.55")
                ),
                400
        );
    }

    @Test
    void minimumAndMaximumRatingsAreAccepted() {
        var minimum = service.createRating(
                movieId, userId, rating("1.0")
        );

        var maximum = service.createRating(
                movieId, secondUserId, rating("10.0")
        );

        assertThat(minimum.score())
                .isEqualByComparingTo("1.0");

        assertThat(maximum.score())
                .isEqualByComparingTo("10.0");
    }

    @Test
    void userCannotUpdateAnotherUsersRating() {
        service.createRating(movieId, userId, rating("8.0"));

        assertStatus(
                () -> service.updateMyRating(
                        movieId, secondUserId, rating("2.0")
                ),
                404
        );
    }

    @Test
    void userCannotDeleteAnotherUsersRating() {
        service.createRating(movieId, userId, rating("8.0"));

        assertStatus(
                () -> service.deleteMyRating(
                        movieId, secondUserId
                ),
                404
        );
    }

    @Test
    void ratingForNonExistingMovieReturnsNotFound() {
        assertStatus(
                () -> service.createRating(
                        Integer.MAX_VALUE,
                        userId,
                        rating("8.0")
                ),
                404
        );
    }

    @Test
    void averageRatingReflectsCreateUpdateAndDelete() {
        assertThat(movieService.getAverageRating(movieId)
                .averageRating()).isEqualTo(0.0);

        service.createRating(movieId, userId, rating("6.0"));
        service.createRating(movieId, secondUserId, rating("8.0"));

        assertThat(movieService.getAverageRating(movieId)
                .averageRating()).isEqualTo(7.0);

        service.updateMyRating(movieId, userId, rating("10.0"));

        assertThat(movieService.getAverageRating(movieId)
                .averageRating()).isEqualTo(9.0);

        service.deleteMyRating(movieId, secondUserId);

        entityManager.flush();

        assertThat(movieService.getAverageRating(movieId)
                .averageRating()).isEqualTo(10.0);

        service.deleteMyRating(movieId, userId);

        entityManager.flush();

        assertThat(movieService.getAverageRating(movieId)
                .averageRating()).isEqualTo(0.0);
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