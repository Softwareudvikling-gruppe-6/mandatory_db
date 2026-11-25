package dk.kea.mandatorydb.repository;

import dk.kea.mandatorydb.model.LoginAccount;

import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@Profile("demo-auth")
public class AuthRepository {

    private final JdbcTemplate jdbc;

    public AuthRepository(final JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public void createUser(
            String username,
            String email,
            String passwordHash) {

        jdbc.update("""
                INSERT INTO AppUser
                    (username, email, password_hash, app_role, is_active)
                VALUES (?, ?, ?, 'USER', TRUE)
                """, username, email, passwordHash);
    }

    public Optional<LoginAccount> findActiveAccountByEmail(
            String email) {

        return jdbc.query("""
                SELECT user_id, username, email, app_role, password_hash
                FROM AppUser
                WHERE email = ? AND is_active = TRUE
                """, (rs, rowNum) -> new LoginAccount(
                        rs.getInt("user_id"),
                        rs.getString("username"),
                        rs.getString("email"),
                        rs.getString("app_role"),
                        rs.getString("password_hash")
                ), email).stream().findFirst();
    }

    public int banUser(String email, int adminId) {

        return jdbc.update("""
                UPDATE AppUser
                SET is_active = FALSE
                WHERE email = ?
                  AND is_active = TRUE
                  AND user_id <> ?
                """, email, adminId);
    }
}