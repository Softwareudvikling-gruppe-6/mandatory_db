package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;

import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.DataGenerateRepository;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoDataGenerateRepository implements DataGenerateRepository {
    private final MongoSupport mongo;

    public MongoDataGenerateRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public void save(Batch batch) {
        insert("movies", batch.movies());
        insert("users", batch.users());
        insert("people", batch.people());
        mongo.collection("awards").insertOne(mongo.document(batch.awards()));
    }

    @Override
    public List<PersonDocument> peopleWithPlaceholderBiography() {
        var people = new ArrayList<PersonDocument>();
        mongo.collection("people").find(eq("biography", PLACEHOLDER_BIOGRAPHY)).limit(8)
                .forEach(document -> people.add(mongo.read(PersonDocument.class, document)));
        return people;
    }

    @Override
    public void saveBiographies(List<PersonDocument> people) {
        for (PersonDocument person : people) {
            if (person.biography() == null) {
                throw new IllegalStateException("A biography is missing");
            }
            long matched = mongo.collection("people").updateOne(
                    eq("_id", person.personId()), set("biography", person.biography())).getMatchedCount();
            if (matched != 1) {
                throw new IllegalStateException("personId " + person.personId() + " is not in this set");
            }
        }
    }

    private void insert(String collection, List<?> records) {
        for (Object record : records) {
            mongo.collection(collection).insertOne(mongo.document(record));
        }
    }
}
