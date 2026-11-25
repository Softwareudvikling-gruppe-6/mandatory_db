package dk.kea.mandatorydb.mysql.repository;

import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.user.UserData;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mysql")
public class MySqlUserRepository implements UserRepository {

    private final JdbcTemplate jdbc;

    public MySqlUserRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void register(String username, String email, String passwordHash) {
        try {
            jdbc.update("""
                    INSERT INTO AppUser (username, email, password_hash, app_role, is_active)
                    VALUES (?, ?, ?, 'USER', TRUE)
                    """, username, email, passwordHash);
        } catch (DuplicateKeyException exception) {
            throw new DuplicateUserException(exception);
        }
    }

    @Override
    public Optional<UserData> findActiveByEmail(String email) {
        List<UserData> users = jdbc.query("""
                SELECT user_id, username, email, password_hash, app_role, is_active
                FROM AppUser
                WHERE email = ? AND is_active = TRUE
                """, (rs, rowNum) -> new UserData(
                rs.getInt("user_id"), rs.getString("username"), rs.getString("email"),
                rs.getString("password_hash"), rs.getString("app_role"), rs.getBoolean("is_active")), email);
        return users.stream().findFirst();
    }

    @Override
    public boolean deactivateByEmail(String email, int excludingUserId) {
        return jdbc.update("""
                UPDATE AppUser
                SET is_active = FALSE
                WHERE email = ? AND is_active = TRUE AND user_id <> ?
                """, email, excludingUserId) > 0;
    }
}
