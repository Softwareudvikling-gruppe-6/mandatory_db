package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.DataGenerateRepository;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.neo4j.driver.Record;
import org.neo4j.driver.Value;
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
    public void save(Batch batch) {
        neo4j.write(tx -> {
            Map<Integer, Long> movies = new HashMap<>();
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
            Map<Integer, Long> people = new HashMap<>();
            for (PersonDocument node : batch.people()) {
                long id = neo4j.nextId(tx, Sequence.PERSON);
                tx.run("""
                        CREATE (:Person {personId: $id, firstName: $firstName, lastName: $lastName, biography: $biography})
                        """, params("id", id, "firstName", node.firstName(), "lastName", node.lastName(),
                        "biography", node.biography()));
                people.put(node.personId(), id);
            }
            long awardId = neo4j.nextId(tx, Sequence.AWARD);
            tx.run("CREATE (:Award {awardId: $id, name: $name, organization: $organization})",
                    params("id", awardId, "name", batch.awards().name(), "organization", batch.awards().organization()));
            UserDocument.Watchlist list = batch.users().get(batch.users().size() - 1).watchlists().get(0);
            long watchlistId = neo4j.nextId(tx, Sequence.WATCHLIST);
            tx.run("""
                    MATCH (u:AppUser {userId: $user})
                    CREATE (u)-[:OWNS]->(:Watchlist {watchlistId: $id, name: $name, description: $description, isPublic: $isPublic})
                    """, params("user", userId, "id", watchlistId, "name", list.name(),
                    "description", list.description(), "isPublic", Boolean.TRUE.equals(list.isPublic())));
            long lastMovie = movies.get(batch.movies().get(batch.movies().size() - 1).movieId());
            tx.run("""
                    MATCH (w:Watchlist {watchlistId: $watchlist}), (m:Movie {movieId: $movie})
                    CREATE (w)-[:CONTAINS]->(m)
                    """, params("watchlist", watchlistId, "movie", lastMovie));
            for (AwardDocument.Nomination nomination : batch.awards().nominations()) {
                Long film = linked(movies, nomination.movieId(), "movieId");
                Long nominee = linked(people, nomination.personId(), "personId");
                if (film == null && nominee == null) {
                    throw new IllegalStateException("A nomination needs a movie or a person");
                }
                long nominationId = neo4j.nextId(tx, Sequence.NOMINATION);
                tx.run("""
                        MATCH (a:Award {awardId: $award})
                        CREATE (n:AwardNomination {nominationId: $id, category: $category, awardYear: $year, isWinner: $winner})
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
                            params("person", linked(people, personId, "personId"), "movie", movieId));
                }
            }
            return null;
        });
    }

    @Override
    public List<PersonDocument> peopleWithPlaceholderBiography() {
        return neo4j.read(tx -> {
            var people = new ArrayList<PersonDocument>();
            tx.run("""
                    MATCH (p:Person) WHERE p.biography = $biography
                    RETURN p.personId AS personId, p.firstName AS firstName, p.lastName AS lastName,
                    p.birthDate AS birthDate, p.deathDate AS deathDate, p.biography AS biography LIMIT 8
                    """, Map.of("biography", PLACEHOLDER_BIOGRAPHY)).forEachRemaining(row -> people.add(
                    new PersonDocument(row.get("personId").asInt(), text(row, "firstName"), text(row, "lastName"),
                            text(row, "birthDate"), text(row, "deathDate"), text(row, "biography"))));
            return people;
        });
    }

    @Override
    public void saveBiographies(List<PersonDocument> people) {
        neo4j.write(tx -> {
            for (PersonDocument person : people) {
                if (person.biography() == null) {
                    throw new IllegalStateException("A biography is missing");
                }
                long matched = tx.run("""
                        MATCH (p:Person {personId: $id}) SET p.biography = $biography RETURN count(p) AS matched
                        """, params("id", person.personId(), "biography", person.biography()))
                        .single().get("matched").asLong();
                if (matched != 1) {
                    throw new IllegalStateException("personId " + person.personId() + " is not in this set");
                }
            }
            return null;
        });
    }

    private static Long linked(Map<Integer, Long> rows, Integer id, String field) {
        if (id == null) {
            return null;
        }
        Long found = rows.get(id);
        if (found == null) {
            throw new IllegalStateException(field + " " + id + " is not in this set");
        }
        return found;
    }

    private static String text(Record row, String key) {
        Value value = row.get(key);
        return value.isNull() ? null : String.valueOf(value.asObject());
    }
}
