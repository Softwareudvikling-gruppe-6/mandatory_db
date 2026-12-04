package dk.kea.mandatorydb.migrator;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete source rows fed into the real writers, including deliberately unused catalog entities.
 */
final class ContractSnapshot {
  static final long AUDIT_ID = 9_007_199_254_740_993L;
  static final LocalDateTime TIME = LocalDateTime.of(2026, 12, 4, 12, 34, 56);
  static final LocalDateTime AUDIT_TIME = TIME.withNano(123456000);

  private ContractSnapshot() {}

  static Map<String, List<String>> columns() throws ReflectiveOperationException {
    var field = MySqlReader.class.getDeclaredField("TABLES");
    field.setAccessible(true);
    Map<String, List<String>> result = new LinkedHashMap<>();
    for (Object table : (List<?>) field.get(null)) {
      Method query = table.getClass().getDeclaredMethod("query");
      query.setAccessible(true);
      String sql = (String) query.invoke(table);
      String name = sql.split("`")[1];
      String selected = sql.substring("SELECT ".length(), sql.indexOf(" FROM "));
      result.put(name, Arrays.asList(selected.split(",\\s*")));
    }
    return result;
  }

  static Map<String, List<Map<String, Object>>> create() throws ReflectiveOperationException {
    var columns = columns();
    Map<String, List<Map<String, Object>>> snapshot = new LinkedHashMap<>();
    columns.keySet().forEach(name -> snapshot.put(name, new ArrayList<>()));
    class Rows {
      void add(String table, Object... values) {
        List<String> names = columns.get(table);
        if (names.size() != values.length) {
          throw new IllegalArgumentException(table + ": expected " + names.size() + " columns");
        }
        Map<String, Object> row = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i++) {
          row.put(names.get(i), values[i]);
        }
        snapshot.get(table).add(row);
      }
    }
    Rows rows = new Rows();
    rows.add("AppUser", 1, "viewer", "viewer@example.test", "hash-1", TIME, true, "USER");
    rows.add("AppUser", 2, "admin", "admin@example.test", "hash-2", TIME, false, "ADMIN");
    rows.add(
        "Movie",
        1,
        "First",
        null,
        "Description",
        LocalDate.of(2020, 2, 29),
        120,
        "PG",
        new BigDecimal("9999999999999.99"),
        new BigDecimal("0.01"),
        1);
    rows.add(
        "Movie", Integer.MAX_VALUE, "Second", "Original", null, null, null, null, null, null, null);
    rows.add("Genre", 1, "Drama", null);
    rows.add("Genre", 2, "Unused genre", "Retained independently");
    rows.add("Franchise", 1, "Saga", null);
    rows.add("Franchise", 2, "Unused franchise", "Retained independently");
    rows.add("MovieGenre", 1, 1);
    rows.add("Rating", 31, 1, 1, new BigDecimal("10.0"), TIME);
    rows.add("Rating", 32, 2, 1, new BigDecimal("1.0"), TIME);
    rows.add("Review", 41, 1, 1, null, "First review", TIME, null, false);
    rows.add("Review", 42, 2, Integer.MAX_VALUE, "Title", "Second review", TIME, TIME, true);
    rows.add("Watchlist", 51, 1, "To watch", null, false, TIME);
    rows.add("Watchlist", 52, 2, "To watch", "Public", true, TIME);
    rows.add("WatchlistMovie", 51, 1, TIME);
    rows.add("WatchlistMovie", 51, Integer.MAX_VALUE, TIME);
    rows.add("WatchlistMovie", 52, 1, TIME);
    for (String type : List.of("SEQUEL", "PREQUEL", "REMAKE", "SPIN_OFF")) {
      rows.add("MovieRelation", 1, Integer.MAX_VALUE, type);
    }
    rows.add("Country", 1, "Denmark", "DK");
    rows.add("Country", 2, "Unused country", "ZZ");
    rows.add("Language", 1, "Danish", "da");
    rows.add("Language", 2, "Unused language", "zz");
    rows.add("ProductionCompany", 1, "Studio", 1900, 1);
    rows.add("ProductionCompany", 2, "Unused studio", null, null);
    rows.add("MovieCountry", 1, 1);
    rows.add("MovieLanguage", 1, 1, true);
    rows.add("MovieLanguage", 1, 2, false);
    rows.add("MovieProductionCompany", 1, 1);
    rows.add(
        "Person",
        1,
        "Actor",
        null,
        LocalDate.of(1900, 1, 1),
        LocalDate.of(2000, 1, 1),
        "Biography");
    rows.add("Person", 2, "Actor", null, null, null, null);
    rows.add("MovieCharacter", 1, "Character", null);
    rows.add("MovieCharacter", 2, "Character", "Names are not unique");
    for (String role : List.of("DIRECTOR", "WRITER", "PRODUCER", "COMPOSER", "CINEMATOGRAPHER")) {
      rows.add("MoviePerson", 1, 1, role);
    }
    rows.add("MovieCharacterCasting", 1, 1, 1, null);
    rows.add("MovieCharacterCasting", 1, 1, 2, 2);
    rows.add("Award", 1, "Prize", "Organization", 1);
    rows.add("Award", 2, "Unused prize", null, null);
    rows.add("AwardNomination", 61, 1, 1, null, "Category", 2020, true);
    rows.add("AwardNomination", 62, 1, null, 1, "Category", 2020, false);
    rows.add("AwardNomination", 63, 1, 1, 1, "Category", 2020, false);
    rows.add(
        "MovieAudit",
        AUDIT_ID,
        999,
        "DELETE",
        "app@host",
        AUDIT_TIME,
        "{\"title\": \"Deleted\", \"budget\": 0.01}",
        null);
    rows.add(
        "MovieAudit", AUDIT_ID + 1, 1, "INSERT", "app@host", TIME, null, "{\"title\": \"First\"}");
    return snapshot;
  }
}
