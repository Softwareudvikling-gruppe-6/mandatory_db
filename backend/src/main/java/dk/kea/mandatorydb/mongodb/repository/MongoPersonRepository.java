package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Aggregates.match;
import static com.mongodb.client.model.Aggregates.sample;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Updates.combine;
import static com.mongodb.client.model.Updates.set;

import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoPersonRepository implements PersonRepository {

    private final MongoSupport mongo;

    public MongoPersonRepository(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public Optional<PersonDocument> randomPerson(String excludedBiography) {
        Document stored = mongo.collection("people").aggregate(List.of(
                match(ne("biography", excludedBiography)),
                sample(1))).first();
        if (stored == null) {
            return Optional.empty();
        }
        return Optional.of(mongo.read(PersonDocument.class, stored));
    }

    @Override
    public void fillEmpty(PersonDocument fields) {
        List<Bson> updates = new ArrayList<>();
        add(updates, "firstName", fields.firstName());
        add(updates, "lastName", fields.lastName());
        add(updates, "birthDate", fields.birthDate());
        add(updates, "deathDate", fields.deathDate());
        add(updates, "biography", fields.biography());
        if (updates.isEmpty()) {
            return;
        }
        Bson update = updates.size() == 1 ? updates.getFirst() : combine(updates);
        long matched = mongo.collection("people")
                .updateOne(eq("_id", fields.personId()), update).getMatchedCount();
        if (matched != 1) {
            throw new IllegalStateException("personId " + fields.personId() + " was not updated");
        }
    }

    private static void add(List<Bson> updates, String field, String value) {
        if (value != null) {
            updates.add(set(field, value));
        }
    }
}
