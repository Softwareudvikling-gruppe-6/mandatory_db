package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.casting.BillingOrderRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditRequest;
import dk.kea.mandatorydb.dto.casting.CastCreditResponse;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.repository.CastRepository;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * A cast credit is a Casting node because it links three nodes: person, character and movie. The
 * unique castingKey identifies the credit.
 */
@Repository
@Profile("neo4j")
public class Neo4jCastRepository implements CastRepository {

    private static final String RETURN = """
             RETURN p.personId AS personId, p.firstName AS firstName, p.lastName AS lastName,
                    ch.characterId AS characterId, ch.name AS characterName, c.billingOrder AS billingOrder
            """;
    private static final String CREDIT = """
            MATCH (p:Person)-[:HAS_CASTING]->(c:Casting {castingKey: $key})-[:IN_MOVIE]->(:Movie),
                  (c)-[:AS_CHARACTER]->(ch:MovieCharacter)
            """;

    private final Neo4jSupport neo4j;

    public Neo4jCastRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public CastCreditResponse addCredit(int movieId, CastCreditRequest request) {
        return neo4j.write(tx -> {
            // Same check order as MySQL, so several missing IDs give the same 404 message.
            Neo4jSupport.requireMovie(tx, movieId);
            require(tx, "MATCH (n:MovieCharacter {characterId: $id})", request.characterId(), "Character not found");
            require(tx, "MATCH (n:Person {personId: $id})", request.personId(), "Person not found");
            String key = key(movieId, request.characterId(), request.personId());
            if (!tx.run("MATCH (c:Casting {castingKey: $key}) RETURN c", Map.of("key", key)).list().isEmpty()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This cast credit already exists");
            }
            return toResponse(tx.run("""
                    MATCH (p:Person {personId: $person}), (ch:MovieCharacter {characterId: $character}),
                          (m:Movie {movieId: $movie})
                    CREATE (p)-[:HAS_CASTING]->(c:Casting {castingKey: $key, billingOrder: $billing})-[:IN_MOVIE]->(m)
                    CREATE (c)-[:AS_CHARACTER]->(ch)
                    """ + RETURN, params("person", request.personId(), "character", request.characterId(),
                    "movie", movieId, "key", key, "billing", request.billingOrder())).single());
        });
    }

    @Override
    public CastCreditResponse updateBillingOrder(int movieId, int characterId, int personId, BillingOrderRequest request) {
        return neo4j.write(tx -> {
            var rows = tx.run(CREDIT + "SET c.billingOrder = $billing" + RETURN,
                    params("key", key(movieId, characterId, personId), "billing", request.billingOrder())).list();
            if (rows.isEmpty()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cast credit not found");
            }
            return toResponse(rows.getFirst());
        });
    }

    @Override
    public void deleteCredit(int movieId, int characterId, int personId) {
        neo4j.write(tx -> {
            if (tx.run("MATCH (c:Casting {castingKey: $key}) DETACH DELETE c",
                    Map.of("key", key(movieId, characterId, personId))).consume().counters().nodesDeleted() == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Cast credit not found");
            }
            return null;
        });
    }

    @Override
    public List<CastCreditResponse> getCast(int movieId, int page, int size) {
        return neo4j.read(tx -> {
            require(tx, "MATCH (n:Movie {movieId: $id})", movieId, "Movie not found");
            return tx.run("""
                    MATCH (p:Person)-[:HAS_CASTING]->(c:Casting)-[:IN_MOVIE]->(:Movie {movieId: $movie}),
                          (c)-[:AS_CHARACTER]->(ch:MovieCharacter)
                    """ + RETURN + """
                    ORDER BY billingOrder, characterId, personId
                    SKIP $skip LIMIT $limit
                    """, Map.of("movie", movieId, "skip", (long) page * size, "limit", size))
                    .list(Neo4jCastRepository::toResponse);
        });
    }

    private static void require(TransactionContext tx, String match, int id, String reason) {
        if (tx.run(match + " RETURN n", Map.of("id", id)).list().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
        }
    }

    private static String key(int movieId, int characterId, int personId) {
        return movieId + ":" + characterId + ":" + personId;
    }

    private static CastCreditResponse toResponse(Record row) {
        return new CastCreditResponse(row.get("personId").asInt(), Neo4jSupport.string(row, "firstName"),
                Neo4jSupport.string(row, "lastName"), row.get("characterId").asInt(),
                Neo4jSupport.string(row, "characterName"), Neo4jSupport.integer(row, "billingOrder"));
    }
}
