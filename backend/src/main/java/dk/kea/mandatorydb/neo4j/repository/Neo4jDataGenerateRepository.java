package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import com.fasterxml.jackson.databind.JsonNode;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.DataGenerateRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("neo4j")
public class Neo4jDataGenerateRepository implements DataGenerateRepository {
    private static final Map<String, String> CREW = Map.of(
            "DIRECTOR", "DIRECTED", "WRITER", "WROTE", "PRODUCER", "PRODUCED",
            "COMPOSER", "COMPOSED_MUSIC_FOR", "CINEMATOGRAPHER", "SHOT");

    private final Neo4jSupport neo4j;

    public Neo4jDataGenerateRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public void save(JsonNode document) {
        neo4j.write(tx -> {
            Map<Integer, Long> movies = new HashMap<>();
            for (JsonNode node : document.path("movies")) {
                long id = neo4j.nextId(tx, Sequence.MOVIE);
                tx.run("""
                        CREATE (:Movie {movieId: $id, title: $title, description: $description,
                        releaseDate: $releaseDate, runtimeMinutes: $runtimeMinutes})
                        """, params("id", id, "title", text(node, "title"), "description", text(node, "description"),
                        "releaseDate", text(node, "releaseDate"), "runtimeMinutes", node.path("runtimeMinutes").asInt()));
                movies.put(node.path("_id").asInt(), id);
            }
            Long userId = null;
            for (JsonNode node : document.path("users")) {
                userId = neo4j.nextId(tx, Sequence.USER);
                tx.run("""
                        CREATE (:AppUser {userId: $id, username: $username, email: $email,
                        passwordHash: $passwordHash, isActive: $isActive})
                        """, params("id", userId, "username", text(node, "username"), "email", text(node, "email"),
                        "passwordHash", text(node, "passwordHash"), "isActive", node.path("isActive").asBoolean()));
            }
            Map<Integer, Long> people = new HashMap<>();
            for (JsonNode node : document.path("people")) {
                long id = neo4j.nextId(tx, Sequence.PERSON);
                tx.run("CREATE (:Person {personId: $id, firstName: $firstName, lastName: $lastName, biography: $biography})",
                        params("id", id, "firstName", text(node, "firstName"), "lastName", text(node, "lastName"),
                                "biography", text(node, "biography")));
                people.put(node.path("_id").asInt(), id);
            }
            long awardId = neo4j.nextId(tx, Sequence.AWARD);
            tx.run("CREATE (:Award {awardId: $id, name: $name, organization: $organization})",
                    params("id", awardId, "name", text(document.path("awards"), "name"),
                            "organization", text(document.path("awards"), "organization")));
            JsonNode list = document.path("users").get(document.path("users").size() - 1).path("watchlists").get(0);
            long watchlistId = neo4j.nextId(tx, Sequence.WATCHLIST);
            tx.run("""
                    MATCH (u:AppUser {userId: $user})
                    CREATE (u)-[:OWNS]->(:Watchlist {watchlistId: $id, name: $name, description: $description, isPublic: $isPublic})
                    """, params("user", userId, "id", watchlistId, "name", text(list, "name"),
                    "description", text(list, "description"), "isPublic", list.path("isPublic").asBoolean()));
            int lastMovie = document.path("movies").get(document.path("movies").size() - 1).path("_id").asInt();
            tx.run("""
                    MATCH (w:Watchlist {watchlistId: $watchlist}), (m:Movie {movieId: $movie})
                    CREATE (w)-[:CONTAINS]->(m)
                    """, params("watchlist", watchlistId, "movie", movies.get(lastMovie)));
            for (JsonNode nomination : document.path("awards").path("nominations")) {
                Long film = linked(movies, nomination, "movieId");
                Long nominee = linked(people, nomination, "personId");
                if (film == null && nominee == null) {
                    throw new IllegalStateException("A nomination needs a movie or a person");
                }
                long nominationId = neo4j.nextId(tx, Sequence.NOMINATION);
                tx.run("""
                        MATCH (a:Award {awardId: $award})
                        CREATE (n:AwardNomination {nominationId: $id, category: $category, awardYear: $year, isWinner: $winner})
                        CREATE (n)-[:FOR_AWARD]->(a)
                        """, params("award", awardId, "id", nominationId, "category", text(nomination, "category"),
                        "year", nomination.path("awardYear").asInt(), "winner", nomination.path("isWinner").asBoolean()));
                if (film != null) {
                    tx.run("""
                            MATCH (n:AwardNomination {nominationId: $id}), (m:Movie {movieId: $movie})
                            CREATE (n)-[:NOMINATED_MOVIE]->(m)
                            """, params("id", nominationId, "movie", film));
                }
                if (nominee != null) {
                    tx.run("""
                            MATCH (n:AwardNomination {nominationId: $id}), (p:Person {personId: $person})
                            CREATE (n)-[:NOMINATED_PERSON]->(p)
                            """, params("id", nominationId, "person", nominee));
                }
            }
            for (JsonNode movieNode : document.path("movies")) {
                long movieId = movies.get(movieNode.path("_id").asInt());
                for (JsonNode credit : movieNode.path("crew")) {
                    String relationship = CREW.get(text(credit, "roleType"));
                    if (relationship == null) {
                        throw new IllegalStateException(text(credit, "roleType"));
                    }
                    tx.run("MATCH (p:Person {personId: $person}), (m:Movie {movieId: $movie}) CREATE (p)-[:"
                                    + relationship + "]->(m)",
                            params("person", linked(people, credit.path("person"), "personId"), "movie", movieId));
                }
            }
            return null;
        });
    }

    @Override
    public List<Map<String, Object>> peopleWithPlaceholderBiography() {
        return neo4j.read(tx -> {
            var rows = new ArrayList<Map<String, Object>>();
            tx.run("""
                    MATCH (p:Person)
                    WHERE p.biography = $biography
                    RETURN p.personId AS id, p.firstName AS firstName, p.lastName AS lastName
                    LIMIT 8
                    """, Map.of("biography", PLACEHOLDER_BIOGRAPHY)).forEachRemaining(row -> rows.add(Map.of(
                    "_id", row.get("id").asInt(),
                    "firstName", row.get("firstName").asString(),
                    "lastName", row.get("lastName").asString())));
            return rows;
        });
    }

    @Override
    public void saveBiographies(JsonNode document) {
        neo4j.write(tx -> {
            for (JsonNode person : document.path("people")) {
                String biography = text(person, "biography");
                if (biography == null) {
                    throw new IllegalStateException("A biography is missing");
                }
                int id = person.path("_id").asInt();
                long matched = tx.run("""
                        MATCH (p:Person {personId: $id})
                        SET p.biography = $biography
                        RETURN count(p) AS matched
                        """, params("id", id, "biography", biography)).single().get("matched").asLong();
                if (matched != 1) {
                    throw new IllegalStateException("_id " + id + " is not in this set");
                }
            }
            return null;
        });
    }

    private static Long linked(Map<Integer, Long> rows, JsonNode node, String field) {
        JsonNode value = node.path(field);
        if (value.isNull() || value.isMissingNode()) {
            return null;
        }
        Long found = rows.get(value.asInt());
        if (found == null) {
            throw new IllegalStateException(field + " " + value.asInt() + " is not in this set");
        }
        return found;
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.path(field);
        return value.isMissingNode() || value.isNull() ? null : value.asText();
    }
}
