package dk.kea.mandatorydb.integration.nosql;

import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Updates.set;

import dk.kea.mandatorydb.mongodb.MongoSupport;
import java.util.ArrayList;
import java.util.List;
import org.bson.Document;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"demo-auth", "mongodb"})
@EnabledIfEnvironmentVariable(named = "RUN_NOSQL_INTEGRATION_TESTS", matches = "true")
class MongoIntegrationTest extends AbstractNoSqlIntegrationTest {

    @Autowired
    MongoSupport mongo;

    @Override
    List<String> auditActions(int movieId) {
        return mongo.collection("movieAudit")
                .find(new Document("movieId", movieId))
                .sort(new Document("_id", 1))
                .map(audit -> audit.getString("actionType"))
                .into(new ArrayList<>());
    }

    @Override
    void makeAdmin(String username) {
        mongo.collection("users").updateOne(eq("username", username), set("appRole", "ADMIN"));
    }
}
