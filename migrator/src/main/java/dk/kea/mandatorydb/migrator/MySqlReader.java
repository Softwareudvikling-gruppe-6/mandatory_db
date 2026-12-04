package dk.kea.mandatorydb.migrator;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class MySqlReader {
    // The full primary key also gives both target writers a stable order for child rows.
    private record Table(String name, String primaryKey, String otherColumns) {
        String query() {
            String columns = otherColumns.isEmpty() ? primaryKey : primaryKey + ", " + otherColumns;
            return "SELECT " + columns + " FROM `" + name + "` ORDER BY " + primaryKey;
        }
    }

    private static final List<Table> TABLES = List.of(
            new Table("AppUser", "user_id", "username, email, password_hash, created_at, is_active, app_role"),
            new Table("Movie", "movie_id", "title, original_title, description, release_date, runtime_minutes,"
                    + " age_rating, budget, revenue, franchise_id"),
            new Table("Genre", "genre_id", "name, description"),
            new Table("Franchise", "franchise_id", "name, description"),
            new Table("MovieGenre", "movie_id, genre_id", ""),
            new Table("Rating", "rating_id", "user_id, movie_id, score, created_at"),
            new Table("Review", "review_id", "user_id, movie_id, title, review_text, created_at,"
                    + " updated_at, contains_spoilers"),
            new Table("Watchlist", "watchlist_id", "user_id, name, description, is_public, created_at"),
            new Table("WatchlistMovie", "watchlist_id, movie_id", "added_at"),
            new Table("MovieRelation", "movie_id, related_movie_id, relation_type", ""),
            new Table("Country", "country_id", "name, country_code"),
            new Table("Language", "language_id", "name, language_code"),
            new Table("ProductionCompany", "company_id", "name, founded_year, country_id"),
            new Table("MovieCountry", "movie_id, country_id", ""),
            new Table("MovieLanguage", "movie_id, language_id", "is_original_language"),
            new Table("MovieProductionCompany", "movie_id, company_id", ""),
            new Table("Person", "person_id", "first_name, last_name, birth_date, death_date, biography"),
            new Table("MovieCharacter", "character_id", "name, description"),
            new Table("MoviePerson", "movie_id, person_id, role_type", ""),
            new Table("MovieCharacterCasting", "movie_id, character_id, person_id", "billing_order"),
            new Table("Award", "award_id", "name, organization, country_id"),
            new Table("AwardNomination", "nomination_id", "award_id, movie_id, person_id, category, award_year, is_winner"),
            new Table("MovieAudit", "audit_id", "movie_id, action_type, changed_by, changed_at, old_data, new_data")
    );

    static Map<String, List<Map<String, Object>>> read(String url, String user, String password) throws SQLException {
        try (var connection = DriverManager.getConnection(url, user, password)) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setReadOnly(true);
            connection.setAutoCommit(false);
            var snapshot = new LinkedHashMap<String, List<Map<String, Object>>>();
            try {
                for (var table : TABLES) {
                    snapshot.put(table.name(), readTable(connection, table));
                }
                connection.commit();
            } catch (SQLException e) {
                connection.rollback();
                throw e;
            }
            return Collections.unmodifiableMap(snapshot);
        }
    }

    private static List<Map<String, Object>> readTable(Connection connection, Table table) throws SQLException {
        try (var statement = connection.createStatement(); var results = statement.executeQuery(table.query())) {
            var columns = results.getMetaData();
            var rows = new ArrayList<Map<String, Object>>();
            while (results.next()) {
                var row = new LinkedHashMap<String, Object>();
                for (int i = 1; i <= columns.getColumnCount(); i++) {
                    row.put(columns.getColumnLabel(i), value(results, columns, i));
                }
                rows.add(Collections.unmodifiableMap(row)); // SQL NULL is a valid value.
            }
            return List.copyOf(rows);
        } catch (SQLException e) {
            System.err.println("Could not read MySQL table " + table.name());
            System.err.println(e.getMessage());
            throw e;
        }
    }

    private static Object value(ResultSet row, ResultSetMetaData columns, int index) throws SQLException {
        return switch (columns.getColumnTypeName(index)) {
            case "DATE" -> row.getObject(index, LocalDate.class);
            case "DATETIME" -> row.getObject(index, LocalDateTime.class);
            case "DECIMAL" -> row.getBigDecimal(index);
            case "JSON" -> row.getString(index);
            default -> row.getObject(index);
        };
    }
}
