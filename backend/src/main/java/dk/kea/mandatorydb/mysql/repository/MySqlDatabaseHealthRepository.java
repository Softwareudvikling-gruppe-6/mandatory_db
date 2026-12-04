package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.repository.DatabaseHealthRepository;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Profile("mysql")
public class MySqlDatabaseHealthRepository implements DatabaseHealthRepository {

    private final JdbcTemplate jdbc;

    public MySqlDatabaseHealthRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void checkConnection() {
        jdbc.queryForObject("SELECT 1", Integer.class);
    }
}
