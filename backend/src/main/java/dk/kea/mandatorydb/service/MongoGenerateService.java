package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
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

    private void insert(String collection, JsonNode nodes) {
        for (JsonNode node : nodes) {
            mongo.insert(Document.parse(node.toString()), collection);
        }
    }
}
