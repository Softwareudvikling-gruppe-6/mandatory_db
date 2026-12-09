package dk.kea.mandatorydb.mongodb.repository;

import com.fasterxml.jackson.databind.JsonNode;
import dk.kea.mandatorydb.repository.DataGenerateRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bson.Document;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoDataGenerateRepository implements DataGenerateRepository {
    private final MongoTemplate mongo;

    public MongoDataGenerateRepository(MongoTemplate mongo) {
        this.mongo = mongo;
    }

    @Override
    public void save(JsonNode document) {
        insert("movies", document.path("movies"));
        insert("users", document.path("users"));
        insert("people", document.path("people"));
        mongo.insert(Document.parse(document.path("awards").toString()), "awards");
    }

    @Override
    public List<Map<String, Object>> peopleWithPlaceholderBiography() {
        Query placeholder = Query.query(Criteria.where("biography").is(PLACEHOLDER_BIOGRAPHY)).limit(8);
        var rows = new ArrayList<Map<String, Object>>();
        rows.addAll(mongo.find(placeholder, Document.class, "people"));
        return rows;
    }

    @Override
    public void saveBiographies(JsonNode document) {
        for (JsonNode person : document.path("people")) {
            JsonNode biography = person.path("biography");
            JsonNode id = person.path("_id");
            if (biography.isMissingNode() || biography.isNull()) {
                throw new IllegalStateException("A biography is missing");
            }
            if (!id.isNumber()) {
                throw new IllegalStateException("A person id is missing");
            }
            long matched = mongo.getCollection("people").updateOne(
                    new Document("_id", id.asInt()),
                    new Document("$set", new Document("biography", biography.asText()))).getMatchedCount();
            if (matched != 1) {
                throw new IllegalStateException("_id " + id.asInt() + " is not in this set");
            }
        }
    }

    private void insert(String collection, JsonNode nodes) {
        for (JsonNode node : nodes) {
            mongo.insert(Document.parse(node.toString()), collection);
        }
    }
}
