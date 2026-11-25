package dk.kea.mandatorydb.mysql;

import dk.kea.mandatorydb.mysql.repository.JpaMovieRepository;
import dk.kea.mandatorydb.repository.AwardRepository;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@Configuration
@Profile("mysql")
@EnableJpaRepositories(basePackageClasses = {JpaMovieRepository.class, AwardRepository.class})
public class MysqlRepositoryConfiguration {
}
