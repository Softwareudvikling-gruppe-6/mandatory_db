package dk.kea.mandatorydb.integration.nosql;

import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"demo-auth", "neo4j"})
@EnabledIfEnvironmentVariable(named = "RUN_NOSQL_INTEGRATION_TESTS", matches = "true")
class Neo4jIntegrationTest extends AbstractNoSqlIntegrationTest {

    @Autowired
    Neo4jSupport neo4j;

    @Override
    List<String> auditActions(int movieId) {
        return neo4j.read(tx -> tx.run("""
                MATCH (audit:MovieAudit {movieId: $movieId})
                RETURN audit.actionType AS action
                ORDER BY audit.auditId
                """, Map.of("movieId", movieId))
                .list(row -> row.get("action").asString()));
    }

    @Override
    void makeAdmin(String username) {
        neo4j.write(tx -> tx.run("""
                MATCH (u:AppUser {username: $username})
                SET u.appRole = 'ADMIN'
                """, Map.of("username", username)).consume());
    }
}
