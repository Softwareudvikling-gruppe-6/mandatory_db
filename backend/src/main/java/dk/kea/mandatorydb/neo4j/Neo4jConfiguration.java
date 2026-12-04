package dk.kea.mandatorydb.neo4j;

import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;

@Configuration
@Profile("neo4j")
public class Neo4jConfiguration {

    @Bean
    Driver neo4jDriver(Environment environment) {
        String uri = environment.getProperty("spring.neo4j.uri", "bolt://neo4j:7687");
        String username = environment.getProperty("spring.neo4j.authentication.username", "neo4j");
        String password = environment.getRequiredProperty("spring.neo4j.authentication.password");
        return GraphDatabase.driver(uri, AuthTokens.basic(username, password));
    }
}
