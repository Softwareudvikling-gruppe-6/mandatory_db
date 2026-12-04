package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.rating.RatingResponse;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.RatingRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

@Repository
@Profile("neo4j")
public class Neo4jRatingRepository implements RatingRepository {

    private static final String MATCH = "MATCH (u:AppUser {userId: $user})-[r:RATED]->(m:Movie {movieId: $movie}) ";
    private static final String FIELDS = " RETURN r.ratingId AS ratingId, r.score AS score, r.createdAt AS createdAt";

    private final Neo4jSupport neo4j;

    public Neo4jRatingRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    /**
     * MERGE finds the RATED relationship between the user and the movie or creates it, so a user can
     * rate a movie only once. If it already existed, ON CREATE did not run and the stored ratingId
     * differs from the new one, which gives 409.
     */
    @Override
    public RatingResponse createRating(int movieId, int userId, BigDecimal score) {
        return neo4j.write(tx -> {
            long ratingId = neo4j.nextId(tx, Sequence.RATING);
            var rows = tx.run("""
                    MATCH (u:AppUser {userId: $user}), (m:Movie {movieId: $movie})
                    MERGE (u)-[r:RATED]->(m)
                    ON CREATE SET r.ratingId = $ratingId, r.score = $score, r.createdAt = $createdAt
                    """ + FIELDS, params("user", userId, "movie", movieId, "ratingId", ratingId,
                    "score", score.doubleValue(), "createdAt", Neo4jSupport.now())).list();
            if (rows.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
            }
            if (rows.getFirst().get("ratingId").asLong() != ratingId) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "You have already rated this movie");
            }
            return response(movieId, rows.getFirst());
        });
    }

    @Override
    public RatingResponse getMyRating(int movieId, int userId) {
        return neo4j.read(tx -> response(movieId, find(tx, movieId, userId)));
    }

    @Override
    public RatingResponse updateMyRating(int movieId, int userId, BigDecimal score) {
        return neo4j.write(tx -> {
            find(tx, movieId, userId);
            return response(movieId, tx.run(MATCH + "SET r.score = $score" + FIELDS,
                    params("user", userId, "movie", movieId, "score", score.doubleValue())).single());
        });
    }

    @Override
    public void deleteMyRating(int movieId, int userId) {
        neo4j.write(tx -> {
            find(tx, movieId, userId);
            return tx.run(MATCH + "DELETE r", ids(movieId, userId)).consume();
        });
    }

    private static Record find(TransactionContext tx, int movieId, int userId) {
        Neo4jSupport.requireMovie(tx, movieId);
        var rows = tx.run(MATCH + FIELDS, ids(movieId, userId)).list();
        if (rows.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Rating not found");
        }
        return rows.getFirst();
    }

    private static Map<String, Object> ids(int movieId, int userId) {
        return Map.of("movie", movieId, "user", userId);
    }

    /** Neo4j stores the score as a double. Scale 1 matches DECIMAL(3,1) in MySQL. */
    private static RatingResponse response(int movieId, Record row) {
        return new RatingResponse(row.get("ratingId").asInt(), movieId,
                BigDecimal.valueOf(row.get("score").asDouble()).setScale(1, RoundingMode.HALF_UP),
                Neo4jSupport.time(row.get("createdAt")));
    }
}
