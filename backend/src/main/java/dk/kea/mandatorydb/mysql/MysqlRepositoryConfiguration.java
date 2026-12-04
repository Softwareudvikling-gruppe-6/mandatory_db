package dk.kea.mandatorydb.mysql;

import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@Profile("mysql")
@EnableJpaRepositories(basePackageClasses = JpaMovieRepository.class)
public class MysqlRepositoryConfiguration {
}
