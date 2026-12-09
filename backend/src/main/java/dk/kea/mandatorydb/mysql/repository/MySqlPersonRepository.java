package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.repository.PersonRepository;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.SqlParameterValue;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class MySqlPersonRepository implements PersonRepository {

    private final JdbcTemplate jdbc;

    public MySqlPersonRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<PersonDocument> randomPerson(String excludedBiography) {
        return jdbc.query("""
                SELECT person_id, first_name, last_name, birth_date, death_date, biography
                FROM Person
                WHERE biography IS NULL OR biography <> ?
                ORDER BY RAND()
                LIMIT 1
                """, (rs, rowNum) -> person(rs), excludedBiography).stream().findFirst();
    }

    @Override
    public void fillEmpty(PersonDocument fields) {
        if (fields.firstName() == null && fields.lastName() == null && fields.birthDate() == null
                && fields.deathDate() == null && fields.biography() == null) {
            return;
        }
        int updated = jdbc.update("""
                UPDATE Person
                SET first_name = COALESCE(?, first_name),
                    last_name = COALESCE(?, last_name),
                    birth_date = COALESCE(?, birth_date),
                    death_date = COALESCE(?, death_date),
                    biography = COALESCE(?, biography)
                WHERE person_id = ?
                """,
                text(fields.firstName()),
                text(fields.lastName()),
                date(fields.birthDate()),
                date(fields.deathDate()),
                text(fields.biography()),
                fields.personId());
        if (updated == 0) {
            throw new IllegalStateException("personId " + fields.personId() + " was not updated");
        }
    }

    private static PersonDocument person(ResultSet rs) throws SQLException {
        return new PersonDocument(rs.getInt("person_id"), rs.getString("first_name"),
                rs.getString("last_name"), date(rs, "birth_date"), date(rs, "death_date"),
                rs.getString("biography"));
    }

    private static String date(ResultSet rs, String column) throws SQLException {
        Date date = rs.getDate(column);
        return date == null ? null : date.toLocalDate().toString();
    }

    private static SqlParameterValue text(String value) {
        return new SqlParameterValue(Types.VARCHAR, value);
    }

    private static SqlParameterValue date(String value) {
        Date date = value == null ? null : Date.valueOf(value);
        return new SqlParameterValue(Types.DATE, date);
    }
}
