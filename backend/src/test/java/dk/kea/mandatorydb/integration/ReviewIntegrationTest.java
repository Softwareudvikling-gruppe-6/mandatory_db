package dk.kea.mandatorydb.integration;

import dk.kea.mandatorydb.dto.auth.RegisterRequest;
import dk.kea.mandatorydb.dto.movie.MovieRequest;
import dk.kea.mandatorydb.dto.review.ReviewRequest;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.service.AuthService;
import dk.kea.mandatorydb.service.MovieService;
import dk.kea.mandatorydb.service.ReviewService;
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
class ReviewIntegrationTest {

    @Autowired
    ReviewService service;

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
                        "IT Review " + UUID.randomUUID(),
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

    private ReviewRequest review() {
        return new ReviewRequest(
                "Great movie",
                "Excellent story and cinematography.",
                false
        );
    }

    @Test
    void publishReviewPersistsInDatabase() {
        var response = service.publishReview(
                movieId, userId, review()
        );

        assertThat(response.reviewId()).isPositive();
        assertThat(response.movieId()).isEqualTo(movieId);
        assertThat(response.title()).isEqualTo("Great movie");

        assertThat(response.reviewText())
                .isEqualTo("Excellent story and cinematography.");

        assertThat(response.containsSpoilers()).isFalse();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM Review WHERE review_id = ?",
                Integer.class,
                response.reviewId()
        )).isEqualTo(1);
    }

    @Test
    void getReviewReturnsPersistedData() {
        var created = service.publishReview(
                movieId, userId, review()
        );

        entityManager.clear();

        var response = service.getReview(created.reviewId());

        assertThat(response.reviewId())
                .isEqualTo(created.reviewId());

        assertThat(response.title())
                .isEqualTo(created.title());

        assertThat(response.reviewText())
                .isEqualTo(created.reviewText());

        assertThat(response.createdAt()).isNotNull();
    }

    @Test
    void updateReviewPersistsChanges() {
        var created = service.publishReview(
                movieId, userId, review()
        );

        var updated = service.updateReview(
                created.reviewId(),
                userId,
                new ReviewRequest(
                        "Updated review",
                        "The ending was especially impressive.",
                        true
                )
        );

        entityManager.flush();
        entityManager.clear();

        var persisted = service.getReview(created.reviewId());

        assertThat(updated.title()).isEqualTo("Updated review");

        assertThat(persisted.title()).isEqualTo("Updated review");

        assertThat(persisted.reviewText())
                .isEqualTo("The ending was especially impressive.");

        assertThat(persisted.containsSpoilers()).isTrue();
    }

    @Test
    void updateReviewTriggersUpdatedAtTimestamp() {
        var created = service.publishReview(
                movieId, userId, review()
        );

        assertThat(jdbc.queryForObject(
                "SELECT updated_at FROM Review WHERE review_id = ?",
                java.time.LocalDateTime.class,
                created.reviewId()
        )).isNull();

        service.updateReview(
                created.reviewId(),
                userId,
                new ReviewRequest(
                        "Updated title",
                        "Updated review text.",
                        false
                )
        );

        entityManager.flush();
        entityManager.clear();

        assertThat(jdbc.queryForObject(
                "SELECT updated_at FROM Review WHERE review_id = ?",
                java.time.LocalDateTime.class,
                created.reviewId()
        )).isNotNull();
    }

    @Test
    void deleteReviewRemovesPersistedRecord() {
        var created = service.publishReview(
                movieId, userId, review()
        );

        service.deleteReview(created.reviewId(), userId);

        entityManager.flush();
        entityManager.clear();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM Review WHERE review_id = ?",
                Integer.class,
                created.reviewId()
        )).isZero();

        assertStatus(
                () -> service.getReview(created.reviewId()),
                404
        );
    }

    @Test
    void duplicateReviewReturnsConflict() {
        service.publishReview(movieId, userId, review());

        assertStatus(
                () -> service.publishReview(
                        movieId, userId, review()
                ),
                409
        );
    }

    @Test
    void blankReviewTextReturnsBadRequest() {
        assertStatus(
                () -> service.publishReview(
                        movieId,
                        userId,
                        new ReviewRequest("Title", "   ", false)
                ),
                400
        );
    }

    @Test
    void titleAboveMaximumLengthReturnsBadRequest() {
        assertStatus(
                () -> service.publishReview(
                        movieId,
                        userId,
                        new ReviewRequest(
                                "a".repeat(151),
                                "Review text",
                                false
                        )
                ),
                400
        );
    }

    @Test
    void maximumTitleLengthIsAccepted() {
        var response = service.publishReview(
                movieId,
                userId,
                new ReviewRequest(
                        "a".repeat(150),
                        "Review text",
                        false
                )
        );

        assertThat(response.title()).hasSize(150);
    }

    @Test
    void blankTitleIsPersistedAsNull() {
        var response = service.publishReview(
                movieId,
                userId,
                new ReviewRequest(
                        "   ",
                        "Review without a title.",
                        false
                )
        );

        assertThat(response.title()).isNull();

        assertThat(jdbc.queryForObject(
                "SELECT title FROM Review WHERE review_id = ?",
                String.class,
                response.reviewId()
        )).isNull();
    }

    @Test
    void movieReviewsSupportPagination() {
        var first = service.publishReview(
                movieId, userId, review()
        );

        var second = service.publishReview(
                movieId, secondUserId, review()
        );

        entityManager.flush();
        entityManager.clear();

        var firstPage = service.getMovieReviews(movieId, 0, 1);
        var secondPage = service.getMovieReviews(movieId, 1, 1);

        assertThat(firstPage).hasSize(1);
        assertThat(secondPage).hasSize(1);

        assertThat(firstPage.getFirst().reviewId())
                .isEqualTo(second.reviewId());

        assertThat(secondPage.getFirst().reviewId())
                .isEqualTo(first.reviewId());

        assertThat(service.getMovieReviews(movieId, 2, 1))
                .isEmpty();
    }

    @Test
    void myReviewsOnlyReturnsCurrentUsersReviews() {
        var ownReview = service.publishReview(
                movieId, userId, review()
        );

        service.publishReview(
                movieId, secondUserId, review()
        );

        entityManager.flush();
        entityManager.clear();

        var reviews = service.getMyReviews(userId, 0, 10);

        assertThat(reviews).hasSize(1);

        assertThat(reviews.getFirst().reviewId())
                .isEqualTo(ownReview.reviewId());
    }

    @Test
    void userCannotUpdateAnotherUsersReview() {
        var created = service.publishReview(
                movieId, userId, review()
        );

        assertStatus(
                () -> service.updateReview(
                        created.reviewId(),
                        secondUserId,
                        new ReviewRequest(
                                "Unauthorized change",
                                "Modified text",
                                false
                        )
                ),
                404
        );
    }

    @Test
    void userCannotDeleteAnotherUsersReview() {
        var created = service.publishReview(
                movieId, userId, review()
        );

        assertStatus(
                () -> service.deleteReview(
                        created.reviewId(), secondUserId
                ),
                404
        );
    }

    @Test
    void reviewForNonExistingMovieReturnsNotFound() {
        assertStatus(
                () -> service.publishReview(
                        Integer.MAX_VALUE,
                        userId,
                        review()
                ),
                404
        );
    }

    @Test
    void invalidPaginationReturnsBadRequest() {
        assertStatus(
                () -> service.getMovieReviews(movieId, -1, 10),
                400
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