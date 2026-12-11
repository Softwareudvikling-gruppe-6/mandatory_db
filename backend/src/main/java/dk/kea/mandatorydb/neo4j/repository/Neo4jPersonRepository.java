package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Repository;

@Repository
@Profile("neo4j")
public class Neo4jPersonRepository implements PersonRepository {
    private final Neo4jClient neo4j;

    public Neo4jPersonRepository(Neo4jClient neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public Optional<PersonDocument> randomPerson() {
        return neo4j.query("""
                MATCH (p:Person)
                RETURN p.personId AS personId, p.firstName AS firstName, p.lastName AS lastName,
                       toString(p.birthDate) AS birthDate, toString(p.deathDate) AS deathDate,
                       p.biography AS biography
                ORDER BY rand()
                LIMIT 1
                """).fetchAs(PersonDocument.class).mappedBy((_, row) -> new PersonDocument(
                row.get("personId").asInt(), Neo4jSupport.string(row, "firstName"),
                Neo4jSupport.string(row, "lastName"), Neo4jSupport.string(row, "birthDate"),
                Neo4jSupport.string(row, "deathDate"),
                Neo4jSupport.string(row, "biography"))).one();
    }

    @Override
    public int save(PersonDocument person) {
        if (person.personId() != null) {
            neo4j.query("""
                    MATCH (p:Person {personId: $personId})
                    SET p.firstName = $firstName, p.lastName = $lastName,
                        p.birthDate = date($birthDate), p.deathDate = date($deathDate),
                        p.biography = $biography
                    """).bindAll(Neo4jSupport.params(
                    "personId", person.personId(), "firstName", person.firstName(),
                    "lastName", person.lastName(), "birthDate", person.birthDate(),
                    "deathDate", person.deathDate(), "biography", person.biography())).run();
            return person.personId();
        }
        return neo4j.query("""
                MATCH (p:Person) WITH coalesce(max(p.personId), 0) + 1 AS personId
                CREATE (n:Person {personId: personId, firstName: $firstName, lastName: $lastName, biography: $biography})
                RETURN personId
                """).bindAll(Neo4jSupport.params("firstName", person.firstName(), "lastName", person.lastName(),
                "biography", person.biography()))
                .fetchAs(Integer.class).mappedBy((_, row) -> row.get("personId").asInt()).one().orElseThrow();
    }
}
