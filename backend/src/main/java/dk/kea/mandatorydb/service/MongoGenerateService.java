package dk.kea.mandatorydb.service;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.service.OpenRouter.Batch;
import java.util.ArrayList;
import java.util.List;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("mongodb")
public class MongoGenerateService {
    private final OpenRouter openRouter;
    private final MongoSupport mongo;

    public MongoGenerateService(OpenRouter openRouter, MongoSupport mongo) {
        this.openRouter = openRouter;
        this.mongo = mongo;
    }

    @PostMapping("/generate")
    public void generate() throws Exception {
        Batch batch = new ObjectMapper().readValue(openRouter.movieDocuments(), Batch.class);
        insert("movies", batch.movies());
        insert("users", batch.users());
        insert("people", batch.people());
        mongo.collection("awards").insertOne(mongo.document(batch.awards()));
    }

    @PostMapping("/enrich")
    public void enrich() throws Exception {
        var people = new ArrayList<PersonDocument>();
        mongo.collection("people").find(eq("biography", OpenRouter.PLACEHOLDER_BIOGRAPHY)).limit(8)
                .forEach(document -> people.add(mongo.read(PersonDocument.class, document)));
        if (people.isEmpty()) {
            return;
        }
        for (PersonDocument person : openRouter.biographies(people)) {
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
