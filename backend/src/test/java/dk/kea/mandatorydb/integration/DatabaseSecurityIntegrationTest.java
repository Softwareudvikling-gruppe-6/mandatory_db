package dk.kea.mandatorydb.integration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@EnabledIfEnvironmentVariable(
        named = "RUN_DB_INTEGRATION_TESTS",
        matches = "true"
)
class DatabaseSecurityIntegrationTest {

    @Test
    void appCanReadMovies() throws SQLException {
        assertAllowed(
                "app",
                "APP_DB_PASSWORD",
                "SELECT movie_id, title FROM Movie LIMIT 1"
        );
    }

    @Test
    void appCanExecuteAverageRatingFunction() throws SQLException {
        assertAllowed(
                "app",
                "APP_DB_PASSWORD",
                "SELECT GetAverageRating(1)"
        );
    }

    @Test
    void appCanExecuteMovieDetailsProcedure() throws SQLException {
        assertAllowed(
                "app",
                "APP_DB_PASSWORD",
                "CALL GetMovieDetails(1)"
        );
    }

    @Test
    void appCannotReadMovieAudit() {
        assertDenied(
                "app",
                "APP_DB_PASSWORD",
                "SELECT * FROM MovieAudit LIMIT 1"
        );
    }

    @Test
    void appCannotModifyUserRoles() {
        assertDenied(
                "app",
                "APP_DB_PASSWORD",
                "UPDATE AppUser SET app_role = 'ADMIN' WHERE 1 = 0"
        );
    }

    @Test
    void appCannotDeleteUsers() {
        assertDenied(
                "app",
                "APP_DB_PASSWORD",
                "DELETE FROM AppUser WHERE 1 = 0"
        );
    }

    @Test
    void appCannotWriteToAuditTable() {
        assertDenied(
                "app",
                "APP_DB_PASSWORD",
                "DELETE FROM MovieAudit WHERE 1 = 0"
        );
    }

    @Test
    void readonlyCanReadMovies() throws SQLException {
        assertAllowed(
                "database_readonly",
                "READONLY_DB_PASSWORD",
                "SELECT * FROM Movie LIMIT 1"
        );
    }

    @Test
    void readonlyCanReadAuditRecords() throws SQLException {
        assertAllowed(
                "database_readonly",
                "READONLY_DB_PASSWORD",
                "SELECT * FROM MovieAudit LIMIT 1"
        );
    }

    @Test
    void readonlyCannotInsertMovies() {
        assertDenied(
                "database_readonly",
                "READONLY_DB_PASSWORD",
                "INSERT INTO Movie (title) VALUES ('Forbidden movie')"
        );
    }

    @Test
    void readonlyCannotUpdateMovies() {
        assertDenied(
                "database_readonly",
                "READONLY_DB_PASSWORD",
                "UPDATE Movie SET title = 'Forbidden' WHERE 1 = 0"
        );
    }

    @Test
    void readonlyCannotDeleteMovies() {
        assertDenied(
                "database_readonly",
                "READONLY_DB_PASSWORD",
                "DELETE FROM Movie WHERE 1 = 0"
        );
    }

    @Test
    void restrictedCanReadPublicAppUsers() throws SQLException {
        assertAllowed(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT * FROM PublicAppUsers LIMIT 1"
        );
    }

    @Test
    void restrictedCanReadPublicMovieCatalog() throws SQLException {
        assertAllowed(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT * FROM PublicMovieCatalog LIMIT 1"
        );
    }

    @Test
    void restrictedCanReadMovieRatings() throws SQLException {
        assertAllowed(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT * FROM MovieRatings LIMIT 1"
        );
    }

    @Test
    void restrictedCannotReadUnderlyingUserTable() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT * FROM AppUser LIMIT 1"
        );
    }

    @Test
    void restrictedCannotReadPasswordHashes() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT password_hash FROM AppUser LIMIT 1"
        );
    }

    @Test
    void restrictedCannotReadUserEmails() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT email FROM AppUser LIMIT 1"
        );
    }

    @Test
    void restrictedCannotReadMovieFinancialData() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT budget, revenue FROM Movie LIMIT 1"
        );
    }

    @Test
    void restrictedCannotReadMovieAudit() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "SELECT * FROM MovieAudit LIMIT 1"
        );
    }

    @Test
    void restrictedCannotUpdateMovies() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "UPDATE Movie SET title = 'Forbidden' WHERE 1 = 0"
        );
    }

    @Test
    void restrictedCannotExecuteMovieDetailsProcedure() {
        assertDenied(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD",
                "CALL GetMovieDetails(1)"
        );
    }

    @Test
    void publicAppUsersDoesNotExposeSensitiveColumns()
            throws SQLException {

        try (var connection = connect(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD"
        );
             var statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT * FROM PublicAppUsers LIMIT 1"
             )) {

            var metadata = result.getMetaData();
            var columns = new java.util.ArrayList<String>();

            for (int i = 1; i <= metadata.getColumnCount(); i++) {
                columns.add(metadata.getColumnLabel(i));
            }

            assertThat(columns).containsExactlyInAnyOrder(
                    "user_id",
                    "username",
                    "created_at",
                    "is_active"
            );

            assertThat(columns).doesNotContain(
                    "email",
                    "password_hash",
                    "app_role"
            );
        }
    }

    @Test
    void publicMovieCatalogDoesNotExposeFinancialColumns()
            throws SQLException {

        try (var connection = connect(
                "database_restricted",
                "RESTRICTED_DB_PASSWORD"
        );
             var statement = connection.createStatement();
             var result = statement.executeQuery(
                     "SELECT * FROM PublicMovieCatalog LIMIT 1"
             )) {

            var metadata = result.getMetaData();
            var columns = new java.util.ArrayList<String>();

            for (int i = 1; i <= metadata.getColumnCount(); i++) {
                columns.add(metadata.getColumnLabel(i));
            }

            assertThat(columns).containsExactlyInAnyOrder(
                    "movie_id",
                    "title",
                    "original_title",
                    "description",
                    "release_date",
                    "runtime_minutes",
                    "age_rating",
                    "franchise_id"
            );

            assertThat(columns).doesNotContain(
                    "budget",
                    "revenue"
            );
        }
    }

    @Test
    void adminCanReadAuditRecords() throws SQLException {
        assertAllowed(
                "database_admin",
                "ADMIN_DB_PASSWORD",
                "SELECT * FROM MovieAudit LIMIT 1"
        );
    }

    @Test
    void adminCanUpdateMovies() throws SQLException {
        assertAllowed(
                "database_admin",
                "ADMIN_DB_PASSWORD",
                "UPDATE Movie SET title = title WHERE 1 = 0"
        );
    }

    @Test
    void migrationAccountCanReadMovies() throws SQLException {
        assertAllowed(
                "app_migrator",
                "MIGRATION_DB_PASSWORD",
                "SELECT * FROM Movie LIMIT 1"
        );
    }

    @Test
    void migrationAccountCanWriteMovies() throws SQLException {
        assertAllowed(
                "app_migrator",
                "MIGRATION_DB_PASSWORD",
                "UPDATE Movie SET title = title WHERE 1 = 0"
        );
    }

    @Test
    void backupAccountCanReadMovies() throws SQLException {
        assertAllowed(
                "app_backup",
                "BACKUP_DB_PASSWORD",
                "SELECT * FROM Movie LIMIT 1"
        );
    }

    @Test
    void backupAccountCannotDeleteMovies() {
        assertDenied(
                "app_backup",
                "BACKUP_DB_PASSWORD",
                "DELETE FROM Movie WHERE 1 = 0"
        );
    }

    private void assertAllowed(
            String username,
            String passwordVariable,
            String sql
    ) throws SQLException {

        try (var connection = connect(username, passwordVariable)) {
            connection.setAutoCommit(false);

            try (var statement = connection.createStatement()) {
                statement.execute(sql);
            } finally {
                connection.rollback();
            }
        }
    }

    private void assertDenied(
            String username,
            String passwordVariable,
            String sql
    ) {
        assertThatThrownBy(() ->
                assertAllowed(username, passwordVariable, sql)
        ).isInstanceOfSatisfying(
                SQLException.class,
                exception -> {
                    assertThat(exception.getSQLState())
                            .isEqualTo("42000");

                    assertThat(exception.getErrorCode())
                            .as("Expected MySQL permission denial")
                            .isIn(1142, 1143, 1370);
                }
        );
    }

    private Connection connect(
            String username,
            String passwordVariable
    ) throws SQLException {

        return DriverManager.getConnection(
                required("SPRING_DATASOURCE_URL"),
                username,
                required(passwordVariable)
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