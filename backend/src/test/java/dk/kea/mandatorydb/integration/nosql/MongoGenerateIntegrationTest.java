package dk.kea.mandatorydb.integration.nosql;

import dk.kea.mandatorydb.integration.AbstractGenerateIntegrationTest;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"demo-auth", "mongodb"})
@EnabledIfEnvironmentVariable(named = "RUN_NOSQL_INTEGRATION_TESTS", matches = "true")
class MongoGenerateIntegrationTest extends AbstractGenerateIntegrationTest {
}
