package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.dto.awardnomination.AwardNominationResponse;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.repository.AwardNominationRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Record;
import org.neo4j.driver.TransactionContext;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Repository;
import org.springframework.web.server.ResponseStatusException;

/**
 * A nomination is a node linked to its award with FOR_AWARD and optionally to a movie and a person.
 * A PUT moves these relationships and keeps the node.
 */
@Repository
@Profile("neo4j")
public class Neo4jAwardNominationRepository implements AwardNominationRepository, AwardRepository {

    private static final String FIELDS = """
            MATCH (n)-[:FOR_AWARD]->(a:Award)
            OPTIONAL MATCH (n)-[:NOMINATED_MOVIE]->(m:Movie)
            OPTIONAL MATCH (n)-[:NOMINATED_PERSON]->(p:Person)
            RETURN n.nominationId AS nominationId, a.awardId AS awardId, a.name AS awardName,
                   n.category AS category, n.awardYear AS awardYear, n.isWinner AS winner,
                   m.movieId AS movieId, m.title AS movieTitle,
                   p.personId AS personId, p.firstName AS firstName, p.lastName AS lastName
            """;
    private static final String CONNECT = """
            MATCH (n:AwardNomination {nominationId: $id}), (a:Award {awardId: $award})
            CREATE (n)-[:FOR_AWARD]->(a)
            WITH n
            OPTIONAL MATCH (m:Movie {movieId: $movie})
            FOREACH (x IN CASE WHEN m IS NULL THEN [] ELSE [m] END | CREATE (n)-[:NOMINATED_MOVIE]->(x))
            WITH n
            OPTIONAL MATCH (p:Person {personId: $person})
            FOREACH (x IN CASE WHEN p IS NULL THEN [] ELSE [p] END | CREATE (n)-[:NOMINATED_PERSON]->(x))
            """;

    private final Neo4jSupport neo4j;

    public Neo4jAwardNominationRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public int save(AwardDocument award) {
        return neo4j.write(tx -> tx.run("""
                        MATCH (a:Award) WITH coalesce(max(a.awardId), 0) + 1 AS awardId
                        CREATE (n:Award {awardId: awardId, name: $name, organization: $organization})
                        RETURN awardId
                        """, params("name", award.name(), "organization", award.organization()))
                .single().get("awardId").asInt());
    }

    @Override
    public AwardNominationResponse create(Nomination request) {
        return neo4j.write(tx -> {
            requireTargets(tx, request);
            long nominationId = neo4j.nextId(tx, Sequence.NOMINATION);
            tx.run("CREATE (:AwardNomination {nominationId: $id, category: $category, awardYear: $year, isWinner: $winner})",
                    params("id", nominationId, "category", request.category(), "year", request.awardYear(),
                            "winner", request.winner())).consume();
            connect(tx, nominationId, request);
            return find(tx, nominationId);
        });
    }

    @Override
    public AwardNominationResponse update(int nominationId, Nomination request) {
        return neo4j.write(tx -> {
            find(tx, nominationId);
            requireTargets(tx, request);
            tx.run("""
                    MATCH (n:AwardNomination {nominationId: $id})-[old:FOR_AWARD|NOMINATED_MOVIE|NOMINATED_PERSON]->()
                    DELETE old
                    """, Map.of("id", nominationId)).consume();
            tx.run("MATCH (n:AwardNomination {nominationId: $id}) "
                            + "SET n.category = $category, n.awardYear = $year, n.isWinner = $winner",
                    params("id", nominationId, "category", request.category(), "year", request.awardYear(),
                            "winner", request.winner())).consume();
            connect(tx, nominationId, request);
            return find(tx, nominationId);
        });
    }

    @Override
    public void delete(int nominationId) {
        neo4j.write(tx -> {
            find(tx, nominationId);
            return tx.run("MATCH (n:AwardNomination {nominationId: $id}) DETACH DELETE n",
                    Map.of("id", nominationId)).consume();
        });
    }

    @Override
    public AwardNominationResponse findById(int nominationId) {
        return neo4j.read(tx -> find(tx, nominationId));
    }

    @Override
    public List<AwardNominationResponse> findByAwardAndYear(int awardId, int year, int page, int size) {
        return neo4j.read(tx -> {
            if (tx.run("MATCH (a:Award {awardId: $award}) RETURN a", Map.of("award", awardId)).list().isEmpty()) {
                throw notFound("Award not found");
            }
            return tx.run("MATCH (n:AwardNomination)-[:FOR_AWARD]->(:Award {awardId: $award}) "
                            + "WHERE n.awardYear = $year WITH n ORDER BY toLower(n.category), n.nominationId "
                            + "SKIP $skip LIMIT $limit " + FIELDS + " ORDER BY toLower(category), nominationId",
                    Map.of("award", awardId, "year", year, "skip", (long) page * size, "limit", size))
                    .list(Neo4jAwardNominationRepository::toResponse);
        });
    }

    private static void connect(TransactionContext tx, long nominationId, Nomination request) {
        tx.run(CONNECT, params("id", nominationId, "award", request.awardId(), "movie", request.movieId(),
                "person", request.personId())).consume();
    }

    /** Same check order as MySQL, so several missing IDs give the same 404 message. */
    private static void requireTargets(TransactionContext tx, Nomination request) {
        if (tx.run("MATCH (a:Award {awardId: $award}) RETURN a", Map.of("award", request.awardId())).list().isEmpty()) {
            throw notFound("Award not found");
        }
        if (request.movieId() != null) {
            Neo4jSupport.requireMovie(tx, request.movieId());
        }
        if (request.personId() != null && tx.run("MATCH (p:Person {personId: $person}) RETURN p",
                Map.of("person", request.personId())).list().isEmpty()) {
            throw notFound("Person not found");
        }
    }

    private static AwardNominationResponse find(TransactionContext tx, long nominationId) {
        var rows = tx.run("MATCH (n:AwardNomination {nominationId: $id}) " + FIELDS, Map.of("id", nominationId)).list();
        if (rows.isEmpty()) {
            throw notFound("Nomination not found");
        }
        return toResponse(rows.getFirst());
    }

    private static AwardNominationResponse toResponse(Record row) {
        return new AwardNominationResponse(row.get("nominationId").asInt(), row.get("awardId").asInt(),
                Neo4jSupport.string(row, "awardName"), row.get("category").asString(), row.get("awardYear").asInt(),
                row.get("winner").asBoolean(), Neo4jSupport.integer(row, "movieId"),
                Neo4jSupport.string(row, "movieTitle"), Neo4jSupport.integer(row, "personId"),
                Neo4jSupport.string(row, "firstName"), Neo4jSupport.string(row, "lastName"));
    }

    private static ResponseStatusException notFound(String reason) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, reason);
    }
}
