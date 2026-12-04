package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.watchlist.WatchlistMovieResponse;
import dk.kea.mandatorydb.dto.watchlist.WatchlistResponse;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.WatchlistRepository;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("neo4j")
public class Neo4jWatchlistRepository implements WatchlistRepository {

    private static final Logger LOG = LoggerFactory.getLogger(Neo4jWatchlistRepository.class);
    private static final String FIELDS = " RETURN w.watchlistId AS watchlistId, w.name AS name, "
            + "w.description AS description, w.isPublic AS isPublic, w.createdAt AS createdAt, u.userId AS ownerId";
    private static final int PREVIEW_SIZE = 10;

    private final Neo4jSupport neo4j;

    public Neo4jWatchlistRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public WatchlistResponse create(int userId, String name, String description, boolean isPublic) {
        return neo4j.write(tx -> {
            long watchlistId = neo4j.nextId(tx, Sequence.WATCHLIST);
            requireFreeName(tx, userId, name, null);
            Record list = tx.run("""
                    MATCH (u:AppUser {userId: $user})
                    CREATE (u)-[:OWNS]->(w:Watchlist {watchlistId: $id, name: $name, description: $description,
                        isPublic: $isPublic, createdAt: $createdAt})
                    """ + FIELDS, params("user", userId, "id", watchlistId, "name", name, "description", description,
                    "isPublic", isPublic, "createdAt", Neo4jSupport.now())).single();
            return toResponse(tx, list, 0, PREVIEW_SIZE);
        });
    }

    @Override
    public List<WatchlistResponse> findByOwner(int userId, int page, int size) {
        return neo4j.read(tx -> tx.run("MATCH (u:AppUser {userId: $user})-[:OWNS]->(w:Watchlist)" + FIELDS
                        + " ORDER BY w.createdAt DESC, w.watchlistId DESC SKIP $skip LIMIT $limit",
                Map.of("user", userId, "skip", (long) page * size, "limit", size)).list().stream()
                .map(list -> toResponse(tx, list, 0, PREVIEW_SIZE)).toList());
    }

    @Override
    public WatchlistResponse findVisible(int watchlistId, Integer viewerId, int page, int size) {
        return neo4j.read(tx -> {
            var rows = tx.run("MATCH (u:AppUser)-[:OWNS]->(w:Watchlist {watchlistId: $id})" + FIELDS,
                    Map.of("id", watchlistId)).list();
            // A private list gives 404 to everyone but its owner.
            if (rows.isEmpty() || !rows.getFirst().get("isPublic").asBoolean()
                    && (viewerId == null || viewerId != rows.getFirst().get("ownerId").asInt())) {
                throw notFound("Watchlist not found");
            }
            return toResponse(tx, rows.getFirst(), page, size);
        });
    }

    @Override
    public WatchlistResponse update(int watchlistId, int userId, String name, String description, Boolean isPublic) {
        return neo4j.write(tx -> {
            requireOwned(tx, watchlistId, userId);
            requireFreeName(tx, userId, name, watchlistId);
            Record list = tx.run("""
                    MATCH (u:AppUser {userId: $user})-[:OWNS]->(w:Watchlist {watchlistId: $id})
                    SET w.name = $name, w.description = $description, w.isPublic = coalesce($isPublic, w.isPublic)
                    """ + FIELDS, params("user", userId, "id", watchlistId, "name", name, "description", description,
                    "isPublic", isPublic)).single();
            return toResponse(tx, list, 0, PREVIEW_SIZE);
        });
    }

    @Override
    public void delete(int watchlistId, int userId) {
        neo4j.write(tx -> {
            requireOwned(tx, watchlistId, userId);
            return tx.run("MATCH (w:Watchlist {watchlistId: $id}) DETACH DELETE w", Map.of("id", watchlistId)).consume();
        });
    }

    /** MERGE keeps one CONTAINS per list and movie, so a repeated PUT keeps the first addedAt. */
    @Override
    public void addMovie(int watchlistId, int movieId, int userId) {
        neo4j.write(tx -> {
            requireOwned(tx, watchlistId, userId);
            Neo4jSupport.requireMovie(tx, movieId);
            return tx.run("""
                    MATCH (w:Watchlist {watchlistId: $list}), (m:Movie {movieId: $movie})
                    MERGE (w)-[c:CONTAINS]->(m)
                    ON CREATE SET c.addedAt = $now
                    """, Map.of("list", watchlistId, "movie", movieId, "now", Neo4jSupport.now())).consume();
        });
    }

    @Override
    public void removeMovie(int watchlistId, int movieId, int userId) {
        neo4j.write(tx -> {
            requireOwned(tx, watchlistId, userId);
            Neo4jSupport.requireMovie(tx, movieId);
            return tx.run("MATCH (:Watchlist {watchlistId: $list})-[c:CONTAINS]->(:Movie {movieId: $movie}) DELETE c",
                    Map.of("list", watchlistId, "movie", movieId)).consume();
        });
    }

    /** Replaces the daily V6 event in MySQL. Removes movies from a watchlist once its owner has rated them. */
    @Scheduled(cron = "@daily")
    public void removeRatedMoviesFromWatchlists() {
        int removed = neo4j.write(tx -> tx.run("""
                MATCH (u:AppUser)-[:OWNS]->(:Watchlist)-[c:CONTAINS]->(m:Movie)<-[:RATED]-(u)
                DELETE c
                """).consume().counters().relationshipsDeleted());
        LOG.info("Watchlist cleanup removed {} rated movies from watchlists", removed);
    }

    private static void requireOwned(TransactionContext tx, int watchlistId, int userId) {
        if (tx.run("MATCH (:AppUser {userId: $user})-[:OWNS]->(w:Watchlist {watchlistId: $id}) RETURN w",
                Map.of("user", userId, "id", watchlistId)).list().isEmpty()) {
            throw notFound("Watchlist not found");
        }
    }

    private static void requireFreeName(TransactionContext tx, int userId, String name, Integer exceptId) {
        boolean taken = tx.run("""
                MATCH (:AppUser {userId: $user})-[:OWNS]->(w:Watchlist)
                WHERE toLower(w.name) = toLower($name) AND w.watchlistId <> coalesce($except, -1)
                RETURN count(w) > 0 AS taken
                """, Neo4jSupport.params("user", userId, "name", name, "except", exceptId)).single().get("taken").asBoolean();
        if (taken) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A watchlist with this name already exists");
        }
    }

    private static WatchlistResponse toResponse(TransactionContext tx, Record list, int page, int size) {
        List<WatchlistMovieResponse> movies = tx.run("""
                MATCH (:Watchlist {watchlistId: $id})-[:CONTAINS]->(m:Movie)
                RETURN m.movieId AS movieId, m.title AS title
                ORDER BY toLower(m.title), m.movieId SKIP $skip LIMIT $limit
                """, Map.of("id", list.get("watchlistId").asInt(), "skip", (long) page * size, "limit", size))
                .list(row -> new WatchlistMovieResponse(row.get("movieId").asInt(), row.get("title").asString()));
        return new WatchlistResponse(list.get("watchlistId").asInt(), list.get("name").asString(),
                Neo4jSupport.string(list, "description"), list.get("isPublic").asBoolean(),
                Neo4jSupport.time(list.get("createdAt")), movies);
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
