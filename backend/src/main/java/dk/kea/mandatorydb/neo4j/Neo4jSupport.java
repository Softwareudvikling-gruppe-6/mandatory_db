package dk.kea.mandatorydb.neo4j;

import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import org.neo4j.driver.Driver;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.neo4j.driver.Value;
import org.neo4j.driver.exceptions.Neo4jException;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

/**
 * Shared helpers for the Neo4j repositories. Runs Cypher in read and write transactions, hands out
 * numeric IDs from IdSequence nodes and reads values from query results.
 */
@Component
@Profile("neo4j")
public class Neo4jSupport {

    public enum Sequence {
        MOVIE("(x:Movie)", "movieId"),
        USER("(x:AppUser)", "userId"),
        PERSON("(x:Person)", "personId"),
        AWARD("(x:Award)", "awardId"),
        RATING("()-[x:RATED]->()", "ratingId"),
        REVIEW("(x:Review)", "reviewId"),
        WATCHLIST("(x:Watchlist)", "watchlistId"),
        NOMINATION("(x:AwardNomination)", "nominationId"),
        MOVIE_AUDIT("(x:MovieAudit)", "auditId");

        private final String pattern;
        private final String property;

        Sequence(String pattern, String property) {
            this.pattern = pattern;
            this.property = property;
        }
    }

    private final Driver driver;

    public Neo4jSupport(Driver driver) {
        this.driver = driver;
    }

    /**
     * A duplicate rejected by a unique constraint becomes 409, and a node deleted by another
     * transaction in the meantime becomes 404.
     */
    public <T> T write(Function<TransactionContext, T> body) {
        try (var session = driver.session()) {
            return session.executeWrite(body::apply);
        } catch (Neo4jException exception) {
            String code = String.valueOf(exception.code());
            if (code.endsWith("ConstraintValidationFailed")) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Already exists", exception);
            }
            if (code.endsWith("EntityNotFound")) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found", exception);
            }
            throw exception;
        }
    }

    public <T> T read(Function<TransactionContext, T> body) {
        try (var session = driver.session()) {
            return session.executeRead(body::apply);
        }
    }

    public static void requireMovie(TransactionContext tx, int movieId) {
        if (tx.run("MATCH (m:Movie {movieId: $id}) RETURN m", Map.of("id", movieId)).list().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Movie not found");
        }
    }

    /**
     * Next numeric ID, like AUTO_INCREMENT. The counter always continues after the highest stored ID,
     * so new IDs never collide with imported ones. Setting _lock locks the counter node, so concurrent
     * creations of the same kind wait for each other.
     */
    public long nextId(TransactionContext tx, Sequence sequence) {
        return tx.run("MATCH " + sequence.pattern + " WITH max(x." + sequence.property + ") AS highest "
                + """
                MERGE (s:IdSequence {name: $name})
                ON CREATE SET s.value = 0
                SET s._lock = true
                WITH s, coalesce(highest, 0) AS highest
                SET s.value = CASE WHEN highest > s.value THEN highest ELSE s.value END + 1
                REMOVE s._lock
                RETURN s.value AS value
                """, Map.of("name", sequence.name())).single().get("value").asLong();
    }

    /** Same timestamp format as the migrator, UTC with whole seconds. */
    public static LocalDateTime now() {
        return LocalDateTime.now(Clock.systemUTC()).truncatedTo(ChronoUnit.SECONDS);
    }

    /** Unlike Map.of, this allows null values. */
    public static Map<String, Object> params(Object... keysAndValues) {
        var params = new HashMap<String, Object>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            params.put((String) keysAndValues[i], keysAndValues[i + 1]);
        }
        return params;
    }

    public static Integer integer(Record row, String key) {
        Value value = row.get(key);
        return value.isNull() ? null : value.asInt();
    }

    public static String string(Record row, String key) {
        Value value = row.get(key);
        return value.isNull() ? null : value.asString();
    }

    public static LocalDateTime time(Value value) {
        return value == null || value.isNull() ? null : value.asLocalDateTime();
    }
}
