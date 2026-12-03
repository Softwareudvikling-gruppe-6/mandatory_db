package dk.kea.mandatorydb.integration;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.UncategorizedSQLException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(
        named = "RUN_DB_INTEGRATION_TESTS",
        matches = "true"
)
class DatabaseIntegrationTest {

    private Connection appConnection;
    private Connection readonlyConnection;

    private JdbcTemplate jdbc;
    private JdbcTemplate readonlyJdbc;

    private int movieId;
    private int userId;

    @BeforeEach
    void setup() throws SQLException {
        String url = required("SPRING_DATASOURCE_URL");

        appConnection = DriverManager.getConnection(
                url,
                "app",
                required("APP_DB_PASSWORD")
        );

        readonlyConnection = DriverManager.getConnection(
                url,
                "database_readonly",
                required("READONLY_DB_PASSWORD")
        );

        appConnection.setAutoCommit(false);

        jdbc = new JdbcTemplate(
                new SingleConnectionDataSource(appConnection, true)
        );

        readonlyJdbc = new JdbcTemplate(
                new SingleConnectionDataSource(readonlyConnection, true)
        );

        movieId = createMovie("IT Database " + UUID.randomUUID());
        userId = createUser();
    }

    @AfterEach
    void cleanup() throws SQLException {
        try {
            if (appConnection != null) {
                try {
                    appConnection.rollback();
                } finally {
                    appConnection.close();
                }
            }
        } finally {
            if (readonlyConnection != null) {
                readonlyConnection.close();
            }
        }
    }

    private int createMovie(String title) {
        jdbc.update(
                "INSERT INTO Movie "
                        + "(title, release_date, runtime_minutes) "
                        + "VALUES (?, '2020-01-01', 120)",
                title
        );

        return jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()",
                Integer.class
        );
    }

    private int createUser() {
        String username = "it-" + UUID.randomUUID();

        jdbc.update(
                "INSERT INTO AppUser "
                        + "(username, email, password_hash, is_active) "
                        + "VALUES (?, ?, ?, TRUE)",
                username,
                username + "@example.test",
                "integration-test-placeholder"
        );

        return jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()",
                Integer.class
        );
    }

    private void createRating(int ownerId, String score) {
        jdbc.update(
                "INSERT INTO Rating (user_id, movie_id, score) "
                        + "VALUES (?, ?, ?)",
                ownerId,
                movieId,
                new BigDecimal(score)
        );
    }

    @Test
    void averageRatingFunctionReturnsZeroWithoutRatings() {
        var average = jdbc.queryForObject(
                "SELECT GetAverageRating(?)",
                BigDecimal.class,
                movieId
        );

        assertThat(average).isEqualByComparingTo("0.0");
    }

    @Test
    void averageRatingFunctionCalculatesCorrectAverage() {
        createRating(userId, "6.0");
        createRating(createUser(), "9.0");

        var average = jdbc.queryForObject(
                "SELECT GetAverageRating(?)",
                BigDecimal.class,
                movieId
        );

        assertThat(average).isEqualByComparingTo("7.5");
    }

    @Test
    void movieRatingsViewReturnsCorrectAggregation() {
        createRating(userId, "6.0");
        createRating(createUser(), "8.0");

        var row = jdbc.queryForMap(
                "SELECT average_rating, number_of_ratings "
                        + "FROM MovieRatings WHERE movie_id = ?",
                movieId
        );

        assertThat((BigDecimal) row.get("average_rating"))
                .isEqualByComparingTo("7.0");

        assertThat(
                ((Number) row.get("number_of_ratings")).intValue()
        ).isEqualTo(2);
    }

    @Test
    void movieRatingsViewIncludesMoviesWithoutRatings() {
        var row = jdbc.queryForMap(
                "SELECT average_rating, number_of_ratings "
                        + "FROM MovieRatings WHERE movie_id = ?",
                movieId
        );

        assertThat(row).containsEntry("average_rating", null);

        assertThat(
                ((Number) row.get("number_of_ratings")).intValue()
        ).isZero();
    }

    @Test
    void movieDetailsProcedureReturnsCorrectData() {
        createRating(userId, "8.0");

        var rows = jdbc.queryForList(
                "CALL GetMovieDetails(?)",
                movieId
        );

        assertThat(rows).hasSize(1);

        var row = rows.getFirst();

        assertThat(((Number) row.get("movie_id")).intValue())
                .isEqualTo(movieId);

        assertThat(
                ((Number) row.get("runtime_minutes")).intValue()
        ).isEqualTo(120);

        assertThat((BigDecimal) row.get("average_rating"))
                .isEqualByComparingTo("8.0");

        assertThat(
                ((Number) row.get("number_of_ratings")).intValue()
        ).isEqualTo(1);
    }

    @Test
    void movieDetailsProcedureReturnsEmptyForUnknownMovie() {
        var rows = jdbc.queryForList(
                "CALL GetMovieDetails(?)",
                Integer.MAX_VALUE
        );

        assertThat(rows).isEmpty();
    }

    @Test
    void genreProcedureReturnsCorrectPaginatedResults() {
        String genre = readonlyJdbc.queryForObject(
                """
                SELECT g.name
                FROM Genre g
                JOIN MovieGenre mg ON mg.genre_id = g.genre_id
                GROUP BY g.genre_id, g.name
                HAVING COUNT(*) >= 2
                ORDER BY g.genre_id
                LIMIT 1
                """,
                String.class
        );

        var expected = readonlyJdbc.queryForList(
                """
                SELECT m.movie_id
                FROM Movie m
                JOIN MovieGenre mg ON mg.movie_id = m.movie_id
                JOIN Genre g ON g.genre_id = mg.genre_id
                WHERE g.name = ?
                ORDER BY m.release_date, m.movie_id
                LIMIT 2
                """,
                Integer.class,
                genre
        );

        var firstPage = jdbc.queryForList(
                "CALL GetMoviesByGenrePage(?, ?, ?)",
                genre,
                1,
                0
        );

        var secondPage = jdbc.queryForList(
                "CALL GetMoviesByGenrePage(?, ?, ?)",
                genre,
                1,
                1
        );

        assertThat(expected).hasSize(2);
        assertThat(firstPage).hasSize(1);
        assertThat(secondPage).hasSize(1);

        assertThat(
                ((Number) firstPage.getFirst().get("movie_id"))
                        .intValue()
        ).isEqualTo(expected.getFirst());

        assertThat(
                ((Number) secondPage.getFirst().get("movie_id"))
                        .intValue()
        ).isEqualTo(expected.get(1));

        assertThat(firstPage.getFirst())
                .containsEntry("genre", genre);

        assertThat(secondPage.getFirst())
                .containsEntry("genre", genre);
    }

    @Test
    void ratingForeignKeyRejectsUnknownMovie() {
        assertThatThrownBy(() -> jdbc.update(
                "INSERT INTO Rating (user_id, movie_id, score) "
                        + "VALUES (?, ?, 8.0)",
                userId,
                Integer.MAX_VALUE
        )).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void ratingCheckConstraintRejectsInvalidScore() {
        assertThatThrownBy(() -> createRating(userId, "10.1"))
                .isInstanceOfSatisfying(
                        UncategorizedSQLException.class,
                        exception -> {
                            SQLException sqlException =
                                    exception.getSQLException();

                            assertThat(sqlException.getErrorCode())
                                    .isEqualTo(3819);

                            assertThat(sqlException.getSQLState())
                                    .isEqualTo("HY000");

                            assertThat(sqlException.getMessage())
                                    .contains("chk_rating_score");
                        }
                );
    }

    @Test
    void deletingMovieCascadesRatingsAndReviews() {
        createRating(userId, "8.0");

        jdbc.update(
                "INSERT INTO Review (user_id, movie_id, review_text) "
                        + "VALUES (?, ?, ?)",
                userId,
                movieId,
                "Integration test review"
        );

        assertThat(countRatings()).isEqualTo(1);
        assertThat(countReviews()).isEqualTo(1);

        jdbc.update(
                "DELETE FROM Movie WHERE movie_id = ?",
                movieId
        );

        assertThat(countRatings()).isZero();
        assertThat(countReviews()).isZero();
    }

    @Test
    void reviewTriggerSetsUpdatedAt() {
        jdbc.update(
                "INSERT INTO Review (user_id, movie_id, review_text) "
                        + "VALUES (?, ?, ?)",
                userId,
                movieId,
                "Original review"
        );

        int reviewId = jdbc.queryForObject(
                "SELECT LAST_INSERT_ID()",
                Integer.class
        );

        assertThat(jdbc.queryForObject(
                "SELECT updated_at FROM Review WHERE review_id = ?",
                Timestamp.class,
                reviewId
        )).isNull();

        jdbc.update(
                "UPDATE Review SET review_text = ? WHERE review_id = ?",
                "Updated review",
                reviewId
        );

        assertThat(jdbc.queryForObject(
                "SELECT updated_at FROM Review WHERE review_id = ?",
                Timestamp.class,
                reviewId
        )).isNotNull();
    }

    @Test
    void auditTriggersRecordInsertUpdateAndDelete()
            throws SQLException {

        String originalTitle = jdbc.queryForObject(
                "SELECT title FROM Movie WHERE movie_id = ?",
                String.class,
                movieId
        );

        String updatedTitle = "IT Audit " + UUID.randomUUID();

        jdbc.update(
                "UPDATE Movie SET title = ? WHERE movie_id = ?",
                updatedTitle,
                movieId
        );

        jdbc.update(
                "DELETE FROM Movie WHERE movie_id = ?",
                movieId
        );

        // Roll back the initial test data.
        appConnection.rollback();

        // Create a separate movie for the committed audit test.
        movieId = createMovie(originalTitle);

        jdbc.update(
                "UPDATE Movie SET title = ? WHERE movie_id = ?",
                updatedTitle,
                movieId
        );

        jdbc.update(
                "DELETE FROM Movie WHERE movie_id = ?",
                movieId
        );

        appConnection.commit();

        var entries = readonlyJdbc.queryForList(
                """
                SELECT action_type, changed_by,
                    JSON_UNQUOTE(
                        JSON_EXTRACT(old_data, '$.title')
                    ) AS old_title,
                    JSON_UNQUOTE(
                        JSON_EXTRACT(new_data, '$.title')
                    ) AS new_title
                FROM MovieAudit
                WHERE movie_id = ?
                ORDER BY audit_id
                """,
                movieId
        );

        assertThat(entries).hasSize(3);

        assertThat(entries.get(0))
                .containsEntry("action_type", "INSERT")
                .containsEntry("new_title", originalTitle);

        assertThat(entries.get(1))
                .containsEntry("action_type", "UPDATE")
                .containsEntry("old_title", originalTitle)
                .containsEntry("new_title", updatedTitle);

        assertThat(entries.get(2))
                .containsEntry("action_type", "DELETE")
                .containsEntry("old_title", updatedTitle);

        for (var entry : entries) {
            assertThat((String) entry.get("changed_by"))
                    .startsWith("app@");
        }

        assertThat(readonlyJdbc.queryForObject(
                "SELECT COUNT(*) FROM Movie WHERE movie_id = ?",
                Integer.class,
                movieId
        )).isZero();
    }

    @Test
    void rollbackRemovesMovieAndAuditRecords()
            throws SQLException {

        jdbc.update(
                "UPDATE Movie SET title = ? WHERE movie_id = ?",
                "Rolled back title",
                movieId
        );

        appConnection.rollback();

        assertThat(readonlyJdbc.queryForObject(
                "SELECT COUNT(*) FROM Movie WHERE movie_id = ?",
                Integer.class,
                movieId
        )).isZero();

        assertThat(readonlyJdbc.queryForObject(
                "SELECT COUNT(*) FROM MovieAudit WHERE movie_id = ?",
                Integer.class,
                movieId
        )).isZero();
    }

    private int countRatings() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM Rating WHERE movie_id = ?",
                Integer.class,
                movieId
        );
    }

    private int countReviews() {
        return jdbc.queryForObject(
                "SELECT COUNT(*) FROM Review WHERE movie_id = ?",
                Integer.class,
                movieId
        );
    }

    private static String required(String name) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    "Missing environment variable: " + name
            );
        }

        return value;
    }
}