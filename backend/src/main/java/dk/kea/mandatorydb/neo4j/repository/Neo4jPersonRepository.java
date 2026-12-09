package dk.kea.mandatorydb.neo4j.repository;

import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.neo4j.driver.Record;
import org.neo4j.driver.Value;
import org.neo4j.driver.types.TypeSystem;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("neo4j")
public class Neo4jPersonRepository implements PersonRepository {

    private final Neo4jSupport neo4j;

    public Neo4jPersonRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public Optional<PersonDocument> randomPerson(String excludedBiography) {
        return neo4j.read(tx -> tx.run("""
                MATCH (p:Person)
                WHERE p.biography IS NULL OR p.biography <> $biography
                RETURN p.personId AS personId, p.firstName AS firstName,
                       p.lastName AS lastName, p.birthDate AS birthDate,
                       p.deathDate AS deathDate, p.biography AS biography
                ORDER BY rand()
                LIMIT 1
                """, params("biography", excludedBiography)).list(row -> new PersonDocument(
                row.get("personId").asInt(),
                text(row.get("firstName")),
                text(row.get("lastName")),
                text(row.get("birthDate")),
                text(row.get("deathDate")),
                text(row.get("biography"))))).stream().findFirst();
    }

    @Override
    public void fillEmpty(PersonDocument fields) {
        if (fields.firstName() == null && fields.lastName() == null && fields.birthDate() == null
                && fields.deathDate() == null && fields.biography() == null) {
            return;
        }
        neo4j.write(tx -> {
            List<Record> rows = tx.run("""
                    MATCH (p:Person {personId: $id})
                    SET p.firstName = coalesce($firstName, p.firstName),
                        p.lastName = coalesce($lastName, p.lastName),
                        p.birthDate = coalesce($birthDate, p.birthDate),
                        p.deathDate = coalesce($deathDate, p.deathDate),
                        p.biography = coalesce($biography, p.biography)
                    RETURN p
                    """, params(
                    "id", fields.personId(),
                    "firstName", fields.firstName(),
                    "lastName", fields.lastName(),
                    "birthDate", date(fields.birthDate()),
                    "deathDate", date(fields.deathDate()),
                    "biography", fields.biography())).list();
            if (rows.isEmpty()) {
                throw new IllegalStateException(
                        "personId " + fields.personId() + " was not updated");
            }
            return null;
        });
    }

    private static LocalDate date(String value) {
        return value == null ? null : LocalDate.parse(value);
    }

    private static String text(Value value) {
        if (value.isNull()) {
            return null;
        }
        if (value.hasType(TypeSystem.getDefault().DATE())) {
            return value.asLocalDate().toString();
        }
        return value.asString();
    }
}
