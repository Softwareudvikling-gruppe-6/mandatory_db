package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.repository.DatabaseHealthRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("mongodb")
public class MongoDatabaseHealthRepository implements DatabaseHealthRepository {

    private final MongoTemplate mongoTemplate;

    public MongoDatabaseHealthRepository(MongoTemplate mongoTemplate) {
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void checkConnection() {
        mongoTemplate.executeCommand("{ ping: 1 }");
    }
}
