package dk.kea.mandatorydb.migrator;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.bson.types.Decimal128;

/** Builds complete documents from the ordered rows of one MySQL snapshot. */
final class MongoModel {
    static final Map<String, String> ROOTS = Map.of(
            "Movie", "movies", "Person", "people", "AppUser", "users", "Award", "awards",
            "MovieAudit", "movieAudit");
    static final Map<String, String> CATALOG = Map.of(
            "Genre", "genre", "Language", "language", "Country", "country", "Franchise", "franchise",
            "ProductionCompany", "productionCompany", "MovieCharacter", "movieCharacter");
    private static final Map<String, String> KEYS = Map.ofEntries(
            Map.entry("Movie", "movieId"), Map.entry("Person", "personId"), Map.entry("AppUser", "userId"),
            Map.entry("Award", "awardId"),
            Map.entry("MovieAudit", "auditId"), Map.entry("Genre", "genreId"), Map.entry("Language", "languageId"),
            Map.entry("Country", "countryId"), Map.entry("Franchise", "franchiseId"),
            Map.entry("ProductionCompany", "companyId"), Map.entry("MovieCharacter", "characterId"),
            Map.entry("Watchlist", "watchlistId"), Map.entry("AwardNomination", "nominationId"));
    private static final DateTimeFormatter MICROSECONDS = DateTimeFormatter.ofPattern("uuuu-MM-dd'T'HH:mm:ss.SSSSSS");

    private final Map<String, List<Document>> rows = new HashMap<>();
    private final Map<String, Map<Object, Document>> index = new HashMap<>();

    MongoModel(Map<String, List<Map<String, Object>>> snapshot) {
        snapshot.forEach((table, source) -> {
            var converted = source.stream().map(MongoModel::fields).toList();
            rows.put(table, converted);
            if (KEYS.containsKey(table)) {
                var byId = new LinkedHashMap<Object, Document>();
                converted.forEach(row -> byId.put(row.get(KEYS.get(table)), row));
                index.put(table, byId);
            }
        });
        validateReferences();
    }

    private void validateReferences() {
        var targets = new HashMap<String, String>();
        KEYS.forEach((table, key) -> targets.put(key, table));
        targets.put("relatedMovieId", "Movie");
        rows.forEach((table, records) -> {
            for (var row : records) {
                row.forEach((key, id) -> {
                    if (table.equals("MovieAudit") && key.equals("movieId")) return; // Deleted movies retain their history.
                    String target = targets.get(key);
                    if (target != null && id != null && !index.get(target).containsKey(id)) {
                        var identity = new Document();
                        row.forEach((k, v) -> {
                            if (k.endsWith("Id") || k.equals("roleType") || k.equals("relationType")) identity.put(k, v);
                        });
                        throw MongoWriter.failure(table + " " + identity + " references missing " + target + " " + id);
                    }
                });
            }
        });
    }

    private Document lookup(String table, Object id) {
        return index.get(table).get(id);
    }

    private static void arrays(Document owner, String... names) {
        for (String name : names) owner.put(name, new ArrayList<Document>());
    }

    @SuppressWarnings("unchecked") // Lists initialized by arrays() contain BSON documents.
    private static void append(Document owner, String name, Document entry) {
        ((List<Document>) owner.get(name)).add(entry);
    }

    private Document personName(Document row) {
        var p = lookup("Person", row.get("personId"));
        return new Document("personId", p.get("personId")).append("firstName", p.get("firstName"))
                .append("lastName", p.get("lastName"));
    }

    Map<String, Map<Object, Document>> documents() {
        for (var company : rows.get("ProductionCompany")) company.put("country", lookup("Country", company.get("countryId")));
        for (var award : rows.get("Award")) {
            award.put("country", lookup("Country", award.get("countryId")));
            arrays(award, "nominations");
        }
        for (var movie : rows.get("Movie")) {
            arrays(movie, "genres", "countries", "languages", "productionCompanies", "cast", "crew", "relations", "awards",
                    "ratings", "reviews");
            movie.put("ratingSummary", new Document("count", 0).append("sum", new Decimal128(BigDecimal.ZERO)));
        }

        embedCatalog("MovieGenre", "Genre", "genres");
        embedCatalog("MovieCountry", "Country", "countries");
        embedCatalog("MovieLanguage", "Language", "languages");
        embedCatalog("MovieProductionCompany", "ProductionCompany", "productionCompanies");
        for (var row : rows.get("MovieCharacterCasting")) {
            append(lookup("Movie", row.get("movieId")), "cast", new Document("actor", personName(row))
                    .append("character", lookup("MovieCharacter", row.get("characterId")))
                    .append("billingOrder", row.get("billingOrder")));
        }
        for (var row : rows.get("MoviePerson")) {
            append(lookup("Movie", row.get("movieId")), "crew",
                    new Document("person", personName(row)).append("roleType", row.get("roleType")));
        }
        for (var row : rows.get("MovieRelation")) {
            append(lookup("Movie", row.get("movieId")), "relations",
                    new Document("relatedMovieId", row.get("relatedMovieId")).append("relationType", row.get("relationType")));
        }
        for (var row : rows.get("AwardNomination")) {
            var award = lookup("Award", row.get("awardId"));
            append(award, "nominations", row);
            if (row.get("movieId") != null) {
                append(lookup("Movie", row.get("movieId")), "awards", new Document(row).append("awardName", award.get("name")));
            }
        }
        for (var user : rows.get("AppUser")) arrays(user, "watchlists", "ratings", "reviews");
        for (var row : rows.get("Review")) {
            embedFeedback("reviews", row, lookup("Movie", row.get("movieId")));
        }
        for (var row : rows.get("Rating")) {
            var movie = lookup("Movie", row.get("movieId"));
            embedFeedback("ratings", row, movie);
            var summary = movie.get("ratingSummary", Document.class);
            var sum = summary.get("sum", Decimal128.class).bigDecimalValue();
            summary.put("sum", new Decimal128(sum.add(row.get("score", Decimal128.class).bigDecimalValue())));
            summary.put("count", summary.getInteger("count") + 1);
        }

        for (var list : rows.get("Watchlist")) {
            arrays(list, "movies");
            append(lookup("AppUser", list.get("userId")), "watchlists", list);
        }
        for (var row : rows.get("WatchlistMovie")) {
            append(lookup("Watchlist", row.get("watchlistId")), "movies",
                    new Document("movieId", row.get("movieId")).append("addedAt", row.get("addedAt")));
        }

        var result = new LinkedHashMap<String, Map<Object, Document>>();
        ROOTS.forEach((table, collection) -> {
            var docs = new LinkedHashMap<Object, Document>();
            for (var row : rows.get(table)) {
                var doc = new Document(row);
                if (table.equals("Movie")) {
                    Object franchiseId = doc.remove("franchiseId");
                    doc.put("franchise", lookup("Franchise", franchiseId));
                }
                Object id = doc.remove(KEYS.get(table));
                doc.put("_id", id);
                docs.put(id, doc);
            }
            result.put(collection, docs);
        });
        var catalog = new LinkedHashMap<Object, Document>();
        CATALOG.forEach((table, type) -> {
            for (var row : rows.get(table)) {
                var entry = new Document(row);
                Object id = entry.remove(KEYS.get(table));
                String key = type + ":" + id;
                catalog.put(key, entry.append("_id", key).append("type", type).append("sourceId", id));
            }
        });
        result.put("catalogEntries", catalog);
        return result;
    }

    private void embedFeedback(String array, Document row, Document movie) {
        var onMovie = new Document(row);
        onMovie.remove("movieId");
        append(movie, array, onMovie);

        var onUser = new Document(row);
        Object userId = onUser.remove("userId");
        append(lookup("AppUser", userId), array, onUser);
    }

    private void embedCatalog(String junction, String catalog, String array) {
        for (var row : rows.get(junction)) {
            var entry = new Document(lookup(catalog, row.get(KEYS.get(catalog))));
            if (row.containsKey("isOriginalLanguage")) entry.put("isOriginalLanguage", row.get("isOriginalLanguage"));
            append(lookup("Movie", row.get("movieId")), array, entry);
        }
    }

    static Document fields(Map<String, Object> row) {
        var result = new Document();
        row.forEach((column, value) -> {
            String[] words = column.split("_");
            var field = new StringBuilder(words[0]);
            for (int i = 1; i < words.length; i++) {
                field.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
            }
            if (column.equals("old_data") || column.equals("new_data")) {
                field.append("Json");
            }
            Object bson = switch (value) {
                case BigDecimal decimal -> new Decimal128(decimal);
                case LocalDate date -> date.toString();
                case LocalDateTime time -> time.format(column.equals("changed_at")
                        ? MICROSECONDS : DateTimeFormatter.ISO_LOCAL_DATE_TIME);
                case null, default -> value;
            };
            result.put(field.toString(), bson);
        });
        return result;
    }

}
