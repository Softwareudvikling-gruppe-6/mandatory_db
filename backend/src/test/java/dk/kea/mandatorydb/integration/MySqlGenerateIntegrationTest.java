package dk.kea.mandatorydb.integration;

import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.test.context.ActiveProfiles;

@ActiveProfiles({"demo-auth", "mysql"})
@EnabledIfEnvironmentVariable(named = "RUN_DB_INTEGRATION_TESTS", matches = "true")
class MySqlGenerateIntegrationTest extends AbstractGenerateIntegrationTest {
}
