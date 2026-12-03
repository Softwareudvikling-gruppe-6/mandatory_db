package dk.kea.mandatorydb.migrator;

import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.ReplaceOneModel;
import com.mongodb.client.model.ReplaceOptions;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.bson.Document;

final class MongoWriter {
    static void migrate(MongoDatabase db, Map<String, List<Map<String, Object>>> snapshot) {
        var documents = new MongoModel(snapshot).documents();
        var collections = db.listCollectionNames().into(new HashSet<>());
        var unexpected = new HashSet<>(collections);
        unexpected.removeAll(documents.keySet());
        unexpected.remove("id_sequences");
        if (!unexpected.isEmpty()) throw failure("Unexpected collection names: " + unexpected);

        for (String name : documents.keySet()) {
            if (!collections.contains(name)) db.createCollection(name);
        }
        db.getCollection("movies").createIndex(Indexes.ascending("genres.name"));
        documents.forEach((name, byId) -> {
            var writes = new ArrayList<ReplaceOneModel<Document>>();
            byId.forEach((id, doc) -> writes.add(
                    new ReplaceOneModel<>(Filters.eq("_id", id), doc, new ReplaceOptions().upsert(true))));
            if (!writes.isEmpty()) db.getCollection(name).bulkWrite(writes);
        });
        verify(db, snapshot, documents);
    }

    // Include the owner even where the SQL primary key alone would identify the child.
    private static final Map<String, List<String>> LINK_KEYS = Map.ofEntries(
            Map.entry("MovieGenre", List.of("movie_id", "genre_id")),
            Map.entry("MovieLanguage", List.of("movie_id", "language_id")),
            Map.entry("MovieCountry", List.of("movie_id", "country_id")),
            Map.entry("MovieProductionCompany", List.of("movie_id", "company_id")),
            Map.entry("MoviePerson", List.of("movie_id", "person_id", "role_type")),
            Map.entry("MovieCharacterCasting", List.of("movie_id", "character_id", "person_id")),
            Map.entry("MovieRelation", List.of("movie_id", "related_movie_id", "relation_type")),
            Map.entry("Watchlist", List.of("user_id", "watchlist_id")),
            Map.entry("WatchlistMovie", List.of("watchlist_id", "movie_id")),
            Map.entry("AwardNomination", List.of("award_id", "nomination_id")));

    private static void verify(MongoDatabase db, Map<String, List<Map<String, Object>>> snapshot,
                               Map<String, Map<Object, Document>> expected) {
        var names = db.listCollectionNames().into(new HashSet<>());
        names.remove("id_sequences");
        if (!names.equals(expected.keySet())) throw failure("Collection names differ: " + names);

        var missing = new HashMap<String, Set<List<Object>>>();
        LINK_KEYS.forEach((table, columns) -> {
            var keys = new HashSet<List<Object>>();
            for (var row : snapshot.get(table)) keys.add(columns.stream().map(row::get).toList());
            missing.put(table, keys);
        });
        var franchises = new HashMap<Object, Document>();
        for (var row : snapshot.get("Franchise")) {
            Object id = row.get("franchise_id");
            franchises.put(id, new Document("franchiseId", id).append("name", row.get("name"))
                    .append("description", row.get("description")));
        }
        var movieFranchises = new HashMap<Object, Document>();
        for (var row : snapshot.get("Movie")) {
            movieFranchises.put(row.get("movie_id"), franchises.get(row.get("franchise_id")));
        }
        var counts = new HashMap<String, Integer>();
        var sourceTables = new HashMap<String, String>();
        MongoModel.ROOTS.forEach((table, collection) -> sourceTables.put(collection, table));
        MongoModel.CATALOG.forEach((table, type) -> sourceTables.put(type, table));
        var ratings = new FeedbackCheck("ratings", "ratingId", snapshot.get("Rating"));
        var reviews = new FeedbackCheck("reviews", "reviewId", snapshot.get("Review"));
        expected.forEach((collection, byId) -> {
            try (var cursor = db.getCollection(collection).find().iterator()) {
                while (cursor.hasNext()) {
                    var doc = cursor.next();
                    var id = doc.get("_id");
                    if (!doc.equals(byId.get(id))) throw failure("Document differs in " + collection + " id " + id);
                    String type = collection.equals("catalogEntries") ? doc.getString("type") : collection;
                    counts.merge(sourceTables.get(type), 1, Integer::sum);
                    switch (collection) {
                        case "movies" -> {
                            ratings.checkMovie(doc);
                            reviews.checkMovie(doc);
                            if (doc.containsKey("franchiseId") || !doc.containsKey("franchise")
                                    || !Objects.equals(doc.get("franchise"), movieFranchises.get(id))) {
                                throw failure("Invalid franchise for Movie id " + id);
                            }
                            for (var d : children(doc, "genres")) found(missing, "MovieGenre", id, d.get("genreId"));
                            for (var d : children(doc, "languages")) found(missing, "MovieLanguage", id, d.get("languageId"));
                            for (var d : children(doc, "countries")) found(missing, "MovieCountry", id, d.get("countryId"));
                            for (var d : children(doc, "productionCompanies"))
                                found(missing, "MovieProductionCompany", id, d.get("companyId"));
                            for (var d : children(doc, "crew"))
                                found(missing, "MoviePerson", id, d.getEmbedded(List.of("person", "personId"), Integer.class), d.get("roleType"));
                            for (var d : children(doc, "cast"))
                                found(missing, "MovieCharacterCasting", id, d.getEmbedded(List.of("character", "characterId"), Integer.class),
                                        d.getEmbedded(List.of("actor", "personId"), Integer.class));
                            for (var d : children(doc, "relations"))
                                found(missing, "MovieRelation", id, d.get("relatedMovieId"), d.get("relationType"));
                        }
                        case "users" -> {
                            ratings.checkUser(doc);
                            reviews.checkUser(doc);
                            for (var list : children(doc, "watchlists")) {
                                found(missing, "Watchlist", id, list.get("watchlistId"));
                                for (var member : children(list, "movies"))
                                    found(missing, "WatchlistMovie", list.get("watchlistId"), member.get("movieId"));
                            }
                        }
                        case "awards" -> {
                            for (var n : children(doc, "nominations")) found(missing, "AwardNomination", id, n.get("nominationId"));
                        }
                    }
                }
            }
        });
        counts.put("Rating", ratings.verifiedRows());
        counts.put("Review", reviews.verifiedRows());
        snapshot.forEach((table, rows) -> {
            int actual = missing.containsKey(table) ? rows.size() - missing.get(table).size() : counts.getOrDefault(table, 0);
            if (actual != rows.size()) throw failure(table + " expected " + rows.size() + " rows, found " + actual);
            System.out.printf("MongoDB %s: %d OK%n", table, actual);
        });
    }

    /** Consume each original SQL ID once on each side, comparing the full reconstructed row. */
    private static final class FeedbackCheck {
        private final String array;
        private final String idField;
        private final Map<Object, Document> missingOnMovie = new HashMap<>();
        private final Map<Object, Document> missingOnUser;
        private final int sourceCount;

        FeedbackCheck(String array, String idField, List<Map<String, Object>> rows) {
            this.array = array;
            this.idField = idField;
            for (var row : rows) {
                var source = MongoModel.fields(row);
                Object id = source.get(idField);
                if (missingOnMovie.put(id, source) != null) throw failure("Repeated source " + idField + " " + id);
            }
            missingOnUser = new HashMap<>(missingOnMovie);
            sourceCount = rows.size();
        }

        void checkMovie(Document movie) {
            check(movie, "movieId", "userId", missingOnMovie);
        }

        void checkUser(Document user) {
            check(user, "userId", "movieId", missingOnUser);
        }

        private void check(Document owner, String ownerKey, String otherKey, Map<Object, Document> missing) {
            var counterparts = new HashSet<Object>();
            for (var entry : children(owner, array)) {
                Object id = entry.get(idField);
                var fullRow = new Document(entry);
                fullRow.put(ownerKey, owner.get("_id"));
                if (entry.containsKey(ownerKey) || !fullRow.equals(missing.remove(id))) {
                    throw failure("Unexpected " + idField + " " + id + " under " + ownerKey + " " + owner.get("_id"));
                }
                if (!counterparts.add(entry.get(otherKey))) {
                    throw failure("Duplicate " + array + " for movie " + fullRow.get("movieId")
                            + " and user " + fullRow.get("userId"));
                }
            }
        }

        int verifiedRows() {
            if (!missingOnMovie.isEmpty() || !missingOnUser.isEmpty()) {
                throw failure(array + " missing on movies: " + missingOnMovie.size()
                        + ", missing on users: " + missingOnUser.size());
            }
            return sourceCount;
        }
    }

    private static List<Document> children(Document doc, String name) {
        return doc.getList(name, Document.class);
    }

    private static void found(Map<String, Set<List<Object>>> missing, String table, Object... key) {
        if (!missing.get(table).remove(List.of(key))) throw failure("Unexpected " + table + " row " + List.of(key));
    }

    static IllegalStateException failure(String detail) {
        System.err.println("MongoDB validation failed: " + detail);
        return new IllegalStateException(detail);
    }
}
