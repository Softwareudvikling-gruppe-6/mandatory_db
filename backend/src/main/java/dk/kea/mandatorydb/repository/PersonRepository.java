package dk.kea.mandatorydb.repository;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;
import static dk.kea.mandatorydb.neo4j.Neo4jSupport.params;

import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mysql.model.Award;
import dk.kea.mandatorydb.mysql.model.Person;
import dk.kea.mandatorydb.mysql.repository.JpaAwardRepository;
import dk.kea.mandatorydb.mysql.repository.JpaPersonRepository;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Stores generated people and awards in whichever database profile is active. */
@Repository
public class PersonRepository {
    private final ObjectProvider<JpaPersonRepository> jpaPeople;
    private final ObjectProvider<JpaAwardRepository> jpaAwards;
    private final ObjectProvider<EntityManager> entityManager;
    private final ObjectProvider<MongoSupport> mongo;
    private final ObjectProvider<Neo4jSupport> neo4j;

    public PersonRepository(ObjectProvider<JpaPersonRepository> jpaPeople, ObjectProvider<JpaAwardRepository> jpaAwards,
                            ObjectProvider<EntityManager> entityManager, ObjectProvider<MongoSupport> mongo,
                            ObjectProvider<Neo4jSupport> neo4j) {
        this.jpaPeople = jpaPeople;
        this.jpaAwards = jpaAwards;
        this.entityManager = entityManager;
        this.mongo = mongo;
        this.neo4j = neo4j;
    }

    public int create(String firstName, String lastName, String biography) {
        if (jpaPeople.getIfAvailable() != null) {
            return jpaPeople.getObject().save(new Person(firstName, lastName, biography)).getPersonId();
        }
        if (mongo.getIfAvailable() != null) {
            int id = (int) mongo.getObject().nextId("person", "people", "_id");
            mongo.getObject().collection("people").insertOne(mongo.getObject().document(
                    new PersonDocument(id, firstName, lastName, null, null, biography)));
            return id;
        }
        return neo4j().write(tx -> {
            int id = (int) neo4j().nextId(tx, Sequence.PERSON);
            tx.run("""
                    CREATE (:Person {personId: $id, firstName: $firstName, lastName: $lastName, biography: $biography})
                    """, params("id", id, "firstName", firstName, "lastName", lastName, "biography", biography))
                    .consume();
            return id;
        });
    }

    public int createAward(String name, String organization) {
        if (jpaAwards.getIfAvailable() != null) {
            return jpaAwards.getObject().save(new Award(name, organization)).getAwardId();
        }
        if (mongo.getIfAvailable() != null) {
            int id = (int) mongo.getObject().nextId("award", "awards", "_id");
            mongo.getObject().collection("awards").insertOne(mongo.getObject().document(
                    new AwardDocument(id, name, organization, null, null, List.of())));
            return id;
        }
        return neo4j().write(tx -> {
            int id = (int) neo4j().nextId(tx, Sequence.AWARD);
            tx.run("CREATE (:Award {awardId: $id, name: $name, organization: $organization})",
                    params("id", id, "name", name, "organization", organization)).consume();
            return id;
        });
    }

    @Transactional
    public List<PersonDocument> placeholders(String biography, int limit) {
        if (entityManager.getIfAvailable() != null) {
            var rows = entityManager.getObject().createQuery("""
                    select p.personId, p.firstName, p.lastName from Person p
                    where p.biography = :biography""", Object[].class)
                    .setParameter("biography", biography).setMaxResults(limit).getResultList();
            var found = new ArrayList<PersonDocument>();
            for (Object[] row : rows) {
                found.add(new PersonDocument((Integer) row[0], (String) row[1], (String) row[2],
                        null, null, biography));
            }
            return found;
        }
        if (mongo.getIfAvailable() != null) {
            var found = new ArrayList<PersonDocument>();
            MongoSupport store = mongo.getObject();
            for (Document document : store.collection("people").find(eq("biography", biography)).limit(limit)) {
                found.add(store.read(PersonDocument.class, document));
            }
            return found;
        }
        return neo4j().read(tx -> tx.run("""
                MATCH (p:Person {biography: $biography})
                RETURN p.personId AS personId, p.firstName AS firstName, p.lastName AS lastName
                LIMIT $limit
                """, params("biography", biography, "limit", limit)).list(row -> new PersonDocument(
                row.get("personId").asInt(), Neo4jSupport.string(row, "firstName"),
                Neo4jSupport.string(row, "lastName"), null, null, biography)));
    }

    @Transactional
    public void updateBiography(int personId, String biography) {
        if (entityManager.getIfAvailable() != null) {
            int updated = entityManager.getObject().createQuery("""
                    update Person p set p.biography = :biography where p.personId = :id""")
                    .setParameter("biography", biography).setParameter("id", personId).executeUpdate();
            if (updated != 1) {
                throw missing(personId);
            }
            return;
        }
        if (mongo.getIfAvailable() != null) {
            long matched = mongo.getObject().collection("people")
                    .updateOne(eq("_id", personId), set("biography", biography)).getMatchedCount();
            if (matched != 1) {
                throw missing(personId);
            }
            return;
        }
        neo4j().write(tx -> {
            var rows = tx.run("MATCH (p:Person {personId: $id}) SET p.biography = $biography RETURN p",
                    params("id", personId, "biography", biography)).list();
            if (rows.isEmpty()) {
                throw missing(personId);
            }
            return null;
        });
    }

    private Neo4jSupport neo4j() {
        Neo4jSupport store = neo4j.getIfAvailable();
        if (store == null) {
            throw new IllegalStateException("No database is active");
        }
        return store;
    }

    private static IllegalStateException missing(int personId) {
        return new IllegalStateException("personId " + personId + " was not updated");
    }
}
