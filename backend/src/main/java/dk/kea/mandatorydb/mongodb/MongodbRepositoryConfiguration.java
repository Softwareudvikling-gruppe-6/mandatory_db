package dk.kea.mandatorydb.mongodb;

import dk.kea.mandatorydb.mongodb.repository.MongoMovieDbRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.repository.config.EnableMongoRepositories;

/**
 * Writes that touch several documents use the driver transactions in MongoSupport, so no Spring
 * transaction manager is configured.
 */
@Configuration
@Profile("mongodb")
@EnableMongoRepositories(basePackageClasses = MongoMovieDbRepository.class)
public class MongodbRepositoryConfiguration {
}
