package dk.kea.mandatorydb.migrator;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Session;
import org.neo4j.driver.Transaction;

final class Neo4jWriter {
    private enum Node {
        Movie("movieId"), AppUser("userId"), Person("personId"), Genre("genreId"),
        Country("countryId"), Language("languageId"), ProductionCompany("companyId"),
        Franchise("franchiseId"), Review("reviewId"), MovieCharacter("characterId"),
        Watchlist("watchlistId"), Award("awardId"), AwardNomination("nominationId"),
        Casting("castingKey"), MovieAudit("auditId");

        final String key;

        Node(String key) {
            this.key = key;
        }

        String table() {
            return this == Casting ? "MovieCharacterCasting" : name();
        }
    }

    private record Edge(String table, Node from, String type, Node to, String... properties) {
        boolean optional() {
            return type.equals("PART_OF") || type.equals("BASED_IN") || type.startsWith("NOMINATED_");
        }
    }

    private static final Map<String, String> FILM_TYPES = Map.of(
            "SEQUEL", "SEQUEL_TO", "PREQUEL", "PREQUEL_TO",
            "REMAKE", "REMAKE_OF", "SPIN_OFF", "SPIN_OFF_OF");
    private static final Map<String, String> CREW_TYPES = Map.of(
            "DIRECTOR", "DIRECTED", "WRITER", "WROTE", "PRODUCER", "PRODUCED",
            "COMPOSER", "COMPOSED_MUSIC_FOR", "CINEMATOGRAPHER", "SHOT");

    private static final List<Edge> EDGES = List.of(
            new Edge("MovieGenre", Node.Movie, "IN_GENRE", Node.Genre),
            new Edge("Movie", Node.Movie, "PART_OF", Node.Franchise),
            new Edge("Rating", Node.AppUser, "RATED", Node.Movie, "ratingId", "score", "createdAt"),
            new Edge("Review", Node.AppUser, "WROTE", Node.Review),
            new Edge("Review", Node.Review, "REVIEWS", Node.Movie),
            new Edge("Watchlist", Node.AppUser, "OWNS", Node.Watchlist),
            new Edge("WatchlistMovie", Node.Watchlist, "CONTAINS", Node.Movie, "addedAt"),
            new Edge("MovieCountry", Node.Movie, "ORIGINATES_FROM", Node.Country),
            new Edge("MovieLanguage", Node.Movie, "USES_LANGUAGE", Node.Language, "isOriginalLanguage"),
            new Edge("MovieProductionCompany", Node.ProductionCompany, "PRODUCED", Node.Movie),
            new Edge("ProductionCompany", Node.ProductionCompany, "BASED_IN", Node.Country),
            new Edge("MovieCharacterCasting", Node.Person, "HAS_CASTING", Node.Casting),
            new Edge("MovieCharacterCasting", Node.Casting, "IN_MOVIE", Node.Movie),
            new Edge("MovieCharacterCasting", Node.Casting, "AS_CHARACTER", Node.MovieCharacter),
            new Edge("Award", Node.Award, "BASED_IN", Node.Country),
            new Edge("AwardNomination", Node.AwardNomination, "FOR_AWARD", Node.Award),
            new Edge("AwardNomination", Node.AwardNomination, "NOMINATED_MOVIE", Node.Movie),
            new Edge("AwardNomination", Node.AwardNomination, "NOMINATED_PERSON", Node.Person));

    // Each batch describes both the write and the independent read of all persisted rows of that type.
    private record Batch(String name, String write, String read, List<Map<String, Object>> rows) {
        void persist(Transaction tx) {
            tx.run("UNWIND $rows AS row " + write, Map.of("rows", rows)).consume();
        }

        void verify(Transaction tx) {
            var missing = new HashSet<>(rows);
            if (missing.size() != rows.size()) throw failure(name + " has duplicate source rows");
            var actual = tx.run(read);
            while (actual.hasNext()) {
                if (!missing.remove(actual.next().asMap())) throw failure(name + " unexpected row or properties");
            }
            if (!missing.isEmpty()) throw failure(name + " missing " + missing.size() + " rows (check endpoints)");
        }
    }

    static void migrate(Session session, Map<String, List<Map<String, Object>>> snapshot) {
        var source = new HashMap<String, List<Map<String, Object>>>();
        snapshot.forEach((table, rows) -> source.put(table, rows.stream().map(row -> convert(table, row)).toList()));
        var batches = new ArrayList<Batch>();
        long nodeCount = 0;
        for (Node node : Node.values()) {
            session.run("CREATE CONSTRAINT IF NOT EXISTS FOR (n:" + node + ") REQUIRE n." + node.key + " IS UNIQUE").consume();
            var batch = nodes(node, source.get(node.table()));
            batches.add(batch);
            nodeCount += batch.rows.size();
        }
        var relationships = new ArrayList<Batch>();
        for (var edge : EDGES) {
            relationships.add(edges(edge, source.get(edge.table), edge.to.key));
        }
        relationships.addAll(typedEdges("MovieRelation", source.get("MovieRelation"), Node.Movie,
                "relatedMovieId", "relationType", FILM_TYPES));
        relationships.addAll(typedEdges("MoviePerson", source.get("MoviePerson"), Node.Person,
                "movieId", "roleType", CREW_TYPES));
        long edgeCount = relationships.stream().mapToLong(batch -> batch.rows.size()).sum();
        batches.addAll(relationships);
        try (var tx = session.beginTransaction()) {
            batches.forEach(batch -> batch.persist(tx));
            batches.forEach(batch -> batch.verify(tx));
            if (tx.run("MATCH (n) RETURN count(n)").single().get(0).asLong() != nodeCount
                    || tx.run("MATCH ()-[r]->() RETURN count(r)").single().get(0).asLong() != edgeCount) {
                throw failure("Unexpected total number of nodes or relationships");
            }
            tx.commit();
        }
        snapshot.forEach((table, rows) -> System.out.printf("Neo4j %s: %d OK%n", table, rows.size()));
        System.out.printf("Neo4j verified %d nodes and %d relationships%n", nodeCount, edgeCount);
    }

    private static Batch nodes(Node node, List<Map<String, Object>> source) {
        var rows = new ArrayList<Map<String, Object>>();
        for (var row : source) {
            var props = new HashMap<>(row);
            // Foreign keys become edges. An audit record keeps the ID of a possibly deleted movie.
            if (node != Node.MovieAudit) props.keySet().removeIf(k -> k.endsWith("Id") && !k.equals(node.key));
            rows.add(Map.of("props", props));
        }
        return new Batch(node.table(), "MERGE (n:" + node + " {" + node.key + ": row.props." + node.key + "}) SET n = row.props",
                "MATCH (n:" + node + ") RETURN properties(n) AS props", rows);
    }

    private static List<Batch> typedEdges(String table, List<Map<String, Object>> source, Node from,
                                          String targetKey, String discriminator, Map<String, String> types) {
        var groups = new HashMap<String, List<Map<String, Object>>>();
        for (String type : types.values()) groups.put(type, new ArrayList<>());
        for (var row : source) {
            String type = types.get(row.get(discriminator));
            if (type == null) throw failure(table + " unknown " + discriminator + " for movie " + row.get("movieId"));
            groups.get(type).add(row);
        }
        var batches = new ArrayList<Batch>();
        groups.forEach((type, rows) -> batches.add(edges(new Edge(table, from, type, Node.Movie), rows, targetKey)));
        return batches;
    }

    private static Batch edges(Edge edge, List<Map<String, Object>> source, String targetKey) {
        var rows = new ArrayList<Map<String, Object>>();
        for (var row : source) {
            Object start = row.get(edge.from.key);
            Object end = row.get(targetKey);
            if (end == null && edge.optional()) continue;
            if (start == null || end == null) throw failure(edge.table + " missing endpoint for " + edge.type);
            var props = new HashMap<String, Object>();
            for (String key : edge.properties) {
                if (row.containsKey(key)) props.put(key, row.get(key));
            }
            rows.add(Map.of("src", start, "dst", end, "props", props));
        }
        return new Batch(edge.table + " " + edge.type,
                "MATCH (a:%s {%s: row.src}), (b:%s {%s: row.dst}) MERGE (a)-[r:%s]->(b) SET r = row.props"
                        .formatted(edge.from, edge.from.key, edge.to, edge.to.key, edge.type),
                "MATCH (a:%s)-[r:%s]->(b:%s) RETURN a.%s AS src, b.%s AS dst, properties(r) AS props"
                        .formatted(edge.from, edge.type, edge.to, edge.from.key, edge.to.key), rows);
    }

    private static Map<String, Object> convert(String table, Map<String, Object> row) {
        var props = new HashMap<String, Object>();
        row.forEach((column, value) -> {
            if (value == null) return; // Neo4j represents null properties by their absence.
            String[] words = column.split("_");
            var key = new StringBuilder(words[0]);
            for (int i = 1; i < words.length; i++) {
                key.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
            }
            Object converted = value;
            switch (column) {
                case "budget", "revenue" -> {
                    key.append("MinorUnits");
                    converted = ((BigDecimal) value).movePointRight(2).longValueExact();
                }
                case "score" -> converted = ((BigDecimal) value).doubleValue();
                case "old_data", "new_data" -> key.append("Json");
                default -> {
                    if (value instanceof Integer number) converted = number.longValue();
                }
            }
            props.put(key.toString(), converted);
        });
        if (table.equals("MovieCharacterCasting")) {
            props.put("castingKey", "%s:%s:%s".formatted(props.get("movieId"), props.get("characterId"), props.get("personId")));
        }
        return props;
    }

    private static IllegalStateException failure(String message) {
        System.err.println("Neo4j verification failed: " + message);
        return new IllegalStateException(message);
    }
}
