package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.service.OpenRouter;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("neo4j")
public class Neo4jGenerateService {
    private static final Map<String, String> CREW = Map.of(
            "DIRECTOR", "DIRECTED", "WRITER", "WROTE", "PRODUCER", "PRODUCED",
            "COMPOSER", "COMPOSED_MUSIC_FOR", "CINEMATOGRAPHER", "SHOT");

    private final OpenRouter openRouter;
    private final Neo4jSupport neo4j;

    public Neo4jGenerateService(OpenRouter openRouter, Neo4jSupport neo4j) {
        this.openRouter = openRouter;
        this.neo4j = neo4j;
    }

    @PostMapping("/generate")
    public void generate() throws Exception {
        Batch batch = new ObjectMapper().readValue(openRouter.movieDocuments(), Batch.class);
        neo4j.write(tx -> {
            var movies = new HashMap<Integer, Long>();
            for (MovieDocument node : batch.movies()) {
                long id = neo4j.nextId(tx, Sequence.MOVIE);
                tx.run("""
                        CREATE (:Movie {movieId: $id, title: $title, description: $description,
                        releaseDate: $releaseDate, runtimeMinutes: $runtimeMinutes})
                        """, params("id", id, "title", node.title(), "description", node.description(),
                        "releaseDate", node.releaseDate(), "runtimeMinutes", node.runtimeMinutes()));
                movies.put(node.movieId(), id);
            }
            Long userId = null;
            for (UserDocument node : batch.users()) {
                userId = neo4j.nextId(tx, Sequence.USER);
                tx.run("""
                        CREATE (:AppUser {userId: $id, username: $username, email: $email,
                        passwordHash: $passwordHash, isActive: $isActive})
                        """, params("id", userId, "username", node.username(), "email", node.email(),
                        "passwordHash", node.passwordHash(), "isActive", Boolean.TRUE.equals(node.isActive())));
            }
            var people = new HashMap<Integer, Long>();
            for (PersonDocument node : batch.people()) {
                long id = neo4j.nextId(tx, Sequence.PERSON);
                tx.run("""
                        CREATE (:Person {personId: $id, firstName: $firstName, lastName: $lastName,
                        biography: $biography})
                        """, params("id", id, "firstName", node.firstName(), "lastName", node.lastName(),
                        "biography", node.biography()));
                people.put(node.personId(), id);
            }
            long awardId = neo4j.nextId(tx, Sequence.AWARD);
            tx.run("CREATE (:Award {awardId: $id, name: $name, organization: $organization})",
                    params("id", awardId, "name", batch.awards().name(),
                            "organization", batch.awards().organization()));
            UserDocument.Watchlist list = batch.users().get(batch.users().size() - 1).watchlists().get(0);
            long watchlistId = neo4j.nextId(tx, Sequence.WATCHLIST);
            tx.run("""
                    MATCH (u:AppUser {userId: $user})
                    CREATE (u)-[:OWNS]->(:Watchlist {watchlistId: $id, name: $name,
                    description: $description, isPublic: $isPublic})
                    """, params("user", userId, "id", watchlistId, "name", list.name(),
                    "description", list.description(), "isPublic", Boolean.TRUE.equals(list.isPublic())));
            long lastMovie = movies.get(batch.movies().get(batch.movies().size() - 1).movieId());
            tx.run("""
                    MATCH (w:Watchlist {watchlistId: $watchlist}), (m:Movie {movieId: $movie})
                    CREATE (w)-[:CONTAINS]->(m)
                    """, params("watchlist", watchlistId, "movie", lastMovie));
            for (AwardDocument.Nomination nomination : batch.awards().nominations()) {
                Long film = id(movies, nomination.movieId());
                Long nominee = id(people, nomination.personId());
                if (film == null && nominee == null) {
                    throw new IllegalStateException("A nomination needs a movie or a person");
                }
                long nominationId = neo4j.nextId(tx, Sequence.NOMINATION);
                tx.run("""
                        MATCH (a:Award {awardId: $award})
                        CREATE (n:AwardNomination {nominationId: $id, category: $category,
                        awardYear: $year, isWinner: $winner})
                        CREATE (n)-[:FOR_AWARD]->(a)
                        """, params("award", awardId, "id", nominationId, "category", nomination.category(),
                        "year", nomination.awardYear(), "winner", Boolean.TRUE.equals(nomination.isWinner())));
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
            for (MovieDocument movieNode : batch.movies()) {
                long movieId = movies.get(movieNode.movieId());
                for (MovieDocument.CrewCredit credit : movieNode.crew()) {
                    String relationship = CREW.get(credit.roleType());
                    if (relationship == null) {
                        throw new IllegalStateException(credit.roleType());
                    }
                    Integer personId = credit.person() == null ? null : credit.person().personId();
                    tx.run("MATCH (p:Person {personId: $person}), (m:Movie {movieId: $movie}) CREATE (p)-[:"
                            + relationship + "]->(m)",
                            params("person", id(people, personId), "movie", movieId));
                }
            }
            return null;
        });
    }

    @PostMapping("/enrich")
    public void enrich() throws Exception {
        List<PersonDocument> people = neo4j.read(tx -> {
            var found = new ArrayList<PersonDocument>();
            tx.run("""
                    MATCH (p:Person) WHERE p.biography = $biography
                    RETURN p.personId AS personId, p.firstName AS firstName, p.lastName AS lastName,
                    p.birthDate AS birthDate, p.deathDate AS deathDate, p.biography AS biography LIMIT 8
                    """, Map.of("biography", OpenRouter.PLACEHOLDER_BIOGRAPHY)).forEachRemaining(row ->
                    found.add(new PersonDocument(row.get("personId").asInt(),
                            Neo4jSupport.string(row, "firstName"), Neo4jSupport.string(row, "lastName"),
                            text(row, "birthDate"), text(row, "deathDate"),
                            Neo4jSupport.string(row, "biography"))));
            return found;
        });
        if (people.isEmpty()) {
            return;
        }
        for (PersonDocument person : openRouter.biographies(people)) {
            if (person.biography() == null) {
                throw new IllegalStateException("A biography is missing");
            }
            neo4j.write(tx -> {
                long matched = tx.run("""
                        MATCH (p:Person {personId: $id}) SET p.biography = $biography
                        RETURN count(p) AS matched
                        """, params("id", person.personId(), "biography", person.biography()))
                        .single().get("matched").asLong();
                if (matched != 1) {
                    throw new IllegalStateException("personId " + person.personId() + " is not in this set");
                }
                return null;
            });
        }
    }

    private static Long id(Map<Integer, Long> rows, Integer key) {
        if (key == null) {
            return null;
        }
        Long found = rows.get(key);
        if (found == null) {
            throw new IllegalStateException(key + " is not in this set");
        }
        return found;
    }

    private static String text(org.neo4j.driver.Record row, String key) {
        var value = row.get(key);
        return value.isNull() ? null : String.valueOf(value.asObject());
    }
}
