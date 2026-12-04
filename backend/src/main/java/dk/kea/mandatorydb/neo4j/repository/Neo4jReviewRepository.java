package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.review.ReviewResponse;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.ReviewRepository;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/** WROTE also links people to movies they wrote, so every query names both labels and the direction. */
@Repository
@Profile("neo4j")
public class Neo4jReviewRepository implements ReviewRepository {

    private static final String PATH = "MATCH (u:AppUser)-[:WROTE]->(r:Review)-[:REVIEWS]->(m:Movie) ";
    private static final String FIELDS = """
             RETURN r.reviewId AS reviewId, m.movieId AS movieId, u.username AS username, r.title AS title,
                    r.reviewText AS reviewText, r.containsSpoilers AS containsSpoilers,
                    r.createdAt AS createdAt, r.updatedAt AS updatedAt
            """;
    private static final String NEWEST_FIRST = " ORDER BY r.createdAt DESC, r.reviewId DESC SKIP $skip LIMIT $limit";

    private final Neo4jSupport neo4j;

    public Neo4jReviewRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public ReviewResponse create(int movieId, int userId, String title, String reviewText, boolean containsSpoilers) {
        return neo4j.write(tx -> {
            // nextId runs first because it makes concurrent reviews wait for each other, so the check
            // below is reliable.
            long reviewId = neo4j.nextId(tx, Sequence.REVIEW);
            Neo4jSupport.requireMovie(tx, movieId);
            if (!tx.run("MATCH (:AppUser {userId: $user})-[:WROTE]->(r:Review)-[:REVIEWS]->(:Movie {movieId: $movie}) "
                    + "RETURN r", Map.of("user", userId, "movie", movieId)).list().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already reviewed this movie");
            }
            return toResponse(tx.run("""
                    MATCH (u:AppUser {userId: $user}), (m:Movie {movieId: $movie})
                    CREATE (u)-[:WROTE]->(r:Review {reviewId: $reviewId, title: $title, reviewText: $reviewText,
                        createdAt: $createdAt, containsSpoilers: $containsSpoilers})-[:REVIEWS]->(m)
                    """ + FIELDS, params("user", userId, "movie", movieId, "reviewId", reviewId, "title", title,
                    "reviewText", reviewText, "createdAt", Neo4jSupport.now(),
                    "containsSpoilers", containsSpoilers)).single());
        });
    }

    @Override
    public List<ReviewResponse> findByMovie(int movieId, int page, int size) {
        return neo4j.read(tx -> {
            Neo4jSupport.requireMovie(tx, movieId);
            return tx.run(PATH + "WHERE m.movieId = $movie" + FIELDS + NEWEST_FIRST,
                    Map.of("movie", movieId, "skip", (long) page * size, "limit", size))
                    .list(Neo4jReviewRepository::toResponse);
        });
    }

    @Override
    public List<ReviewResponse> findByUser(int userId, int page, int size) {
        return neo4j.read(tx -> tx.run(PATH + "WHERE u.userId = $user" + FIELDS + NEWEST_FIRST,
                Map.of("user", userId, "skip", (long) page * size, "limit", size)).list(Neo4jReviewRepository::toResponse));
    }

    @Override
    public ReviewResponse findById(int reviewId) {
        return neo4j.read(tx -> {
            var rows = tx.run(PATH + "WHERE r.reviewId = $review" + FIELDS, Map.of("review", reviewId)).list();
            if (rows.isEmpty()) {
                throw notFound("Review not found");
            }
            return toResponse(rows.getFirst());
        });
    }

    @Override
    public ReviewResponse update(int reviewId, int userId, String title, String reviewText, boolean containsSpoilers) {
        return neo4j.write(tx -> {
            owned(tx, reviewId, userId);
            return toResponse(tx.run(PATH + """
                    WHERE r.reviewId = $review AND u.userId = $user
                    SET r.title = $title, r.reviewText = $reviewText, r.containsSpoilers = $containsSpoilers,
                        r.updatedAt = $now
                    """ + FIELDS, params("review", reviewId, "user", userId, "title", title, "reviewText", reviewText,
                    "containsSpoilers", containsSpoilers, "now", Neo4jSupport.now())).single());
        });
    }

    @Override
    public void delete(int reviewId, int userId) {
        neo4j.write(tx -> {
            owned(tx, reviewId, userId);
            return tx.run("MATCH (r:Review {reviewId: $review}) DETACH DELETE r", Map.of("review", reviewId)).consume();
        });
    }

    /** Another user's review gives 404, as in MySQL. */
    private static ReviewResponse owned(TransactionContext tx, int reviewId, int userId) {
        var rows = tx.run(PATH + "WHERE r.reviewId = $review AND u.userId = $user" + FIELDS,
                Map.of("review", reviewId, "user", userId)).list();
        if (rows.isEmpty()) {
            throw notFound("Review not found");
        }
        return toResponse(rows.getFirst());
    }

    private static ReviewResponse toResponse(Record row) {
        return new ReviewResponse(row.get("reviewId").asInt(), row.get("movieId").asInt(),
                row.get("username").asString(), Neo4jSupport.string(row, "title"), row.get("reviewText").asString(),
                row.get("containsSpoilers").asBoolean(), Neo4jSupport.time(row.get("createdAt")),
                Neo4jSupport.time(row.get("updatedAt")));
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
