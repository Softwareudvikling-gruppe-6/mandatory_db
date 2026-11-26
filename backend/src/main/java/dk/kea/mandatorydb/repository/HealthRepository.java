package dk.kea.mandatorydb.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HealthRepository {

    private final JdbcTemplate jdbc;

    public HealthRepository(final JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Integer checkDatabase() {
        return jdbc.queryForObject("SELECT 1", Integer.class);
    }
}