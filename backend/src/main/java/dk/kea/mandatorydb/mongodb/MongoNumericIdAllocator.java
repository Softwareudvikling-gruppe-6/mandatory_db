package dk.kea.mandatorydb.mongodb;

import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import java.util.List;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("mongodb")
public class MongoNumericIdAllocator {

    private final MongoTemplate mongoTemplate;

    public MongoNumericIdAllocator(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    public int next(String sequenceName, int importedMaximum) {
        Bson filter = new Document("_id", sequenceName);
        List<Bson> update = List.of(new Document("$set", new Document("value", new Document("$add", List.of(
                new Document("$max", List.of(new Document("$ifNull", List.of("$value", 0)), importedMaximum)),
                1)))));
        Document sequence = mongoTemplate.getCollection("id_sequences").findOneAndUpdate(
                filter, update, new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER));
        return sequence.getInteger("value");
    }
}
