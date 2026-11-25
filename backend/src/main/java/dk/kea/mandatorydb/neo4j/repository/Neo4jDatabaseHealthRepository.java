package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.repository.DatabaseHealthRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.stereotype.Component;

@Component
@Profile("neo4j")
public class Neo4jDatabaseHealthRepository implements DatabaseHealthRepository {

    private final Neo4jClient neo4jClient;

    public Neo4jDatabaseHealthRepository(Neo4jClient neo4jClient) {
        this.neo4jClient = neo4jClient;
    }

    @Override
    public void checkConnection() {
        neo4jClient.query("RETURN 1 AS db").run();
    }
}
