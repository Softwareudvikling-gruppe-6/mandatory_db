package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Profile("mongodb")
public class MongoGenerateService {
    private final OpenRouter openRouter;
    private final MongoTemplate mongo;

    public MongoGenerateService(OpenRouter openRouter, MongoTemplate mongo) {
        this.openRouter = openRouter;
        this.mongo = mongo;
    }

    @PostMapping("/generate")
    public void generate() throws Exception {
        JsonNode doc = new ObjectMapper().readTree(openRouter.movieDocuments());
        insert("movies", doc.path("movies"));
        insert("users", doc.path("users"));
        insert("people", doc.path("people"));
        mongo.insert(Document.parse(doc.path("awards").toString()), "awards");
    }

    @PostMapping("/enrich")
    public void enrich() throws Exception {
        Query placeholderBiography = Query.query(Criteria.where("biography").is("Fictional film industry professional.")).limit(8);
        List<Document> people = mongo.find(placeholderBiography, Document.class, "people");
        if (people.isEmpty()) {
            return;
        }
        JsonNode returned = new ObjectMapper().readTree(openRouter.biographies(people));
        for (JsonNode person : returned.path("people")) {
            JsonNode biography = person.path("biography");
            JsonNode id = person.path("_id");
            if (biography.isMissingNode() || biography.isNull()) throw new IllegalStateException("A biography is missing");
            if (!id.isNumber()) throw new IllegalStateException("A person id is missing");
            long matched = mongo.getCollection("people").updateOne(
                    new Document("_id", id.asInt()),
                    new Document("$set", new Document("biography", biography.asText()))).getMatchedCount();
            if (matched != 1) throw new IllegalStateException("_id " + id.asInt() + " is not in this set");
        }
    }

    private void insert(String collection, JsonNode nodes) {
        for (JsonNode node : nodes) {
            mongo.insert(Document.parse(node.toString()), collection);
        }
    }

}
