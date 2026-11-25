package dk.kea.mandatorydb.neo4j;

import dk.kea.mandatorydb.neo4j.repository.Neo4jMovieDbRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.Driver;
import org.neo4j.driver.GraphDatabase;
import org.springframework.data.neo4j.repository.config.EnableNeo4jRepositories;
import org.springframework.data.neo4j.core.Neo4jClient;

@Configuration
@Profile("neo4j")
@EnableNeo4jRepositories(basePackageClasses = Neo4jMovieDbRepository.class)
public class Neo4jRepositoryConfiguration {

    @Bean
    Driver neo4jDriver(Environment environment) {
        String uri = environment.getProperty("spring.neo4j.uri", "bolt://neo4j:7687");
        String username = environment.getProperty("spring.neo4j.authentication.username", "neo4j");
        String password = environment.getProperty("spring.neo4j.authentication.password", "mandatory-db-local");
        return GraphDatabase.driver(uri, AuthTokens.basic(username, password));
    }

    @Bean
    ApplicationRunner createNeo4jConstraints(Neo4jClient neo4jClient) {
        return args -> {
            neo4jClient.query("CREATE CONSTRAINT movie_id_unique IF NOT EXISTS FOR (m:Movie) REQUIRE m.movieId IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT genre_id_unique IF NOT EXISTS FOR (g:Genre) REQUIRE g.genreId IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT genre_name_unique IF NOT EXISTS FOR (g:Genre) REQUIRE g.name IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT franchise_id_unique IF NOT EXISTS FOR (f:Franchise) REQUIRE f.franchiseId IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT user_id_unique IF NOT EXISTS FOR (u:User) REQUIRE u.userId IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT user_email_unique IF NOT EXISTS FOR (u:User) REQUIRE u.email IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT user_email_normalized_unique IF NOT EXISTS FOR (u:User) REQUIRE u.emailNormalized IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT user_username_unique IF NOT EXISTS FOR (u:User) REQUIRE u.username IS UNIQUE").run();
            neo4jClient.query("CREATE CONSTRAINT id_sequence_name_unique IF NOT EXISTS FOR (s:IdSequence) REQUIRE s.name IS UNIQUE").run();
            neo4jClient.query("CREATE INDEX movie_title_idx IF NOT EXISTS FOR (m:Movie) ON (m.title)").run();
            neo4jClient.query("CREATE INDEX movie_release_date_idx IF NOT EXISTS FOR (m:Movie) ON (m.releaseDate)").run();
        };
    }
}
