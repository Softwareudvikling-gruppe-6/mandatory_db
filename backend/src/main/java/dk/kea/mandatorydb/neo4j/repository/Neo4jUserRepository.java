package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.neo4j.Neo4jSupport;
import dk.kea.mandatorydb.neo4j.Neo4jSupport.Sequence;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.user.UserData;
import java.util.Map;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

@Repository
@Profile("neo4j")
public class Neo4jUserRepository implements UserRepository {

    private final Neo4jSupport neo4j;

    public Neo4jUserRepository(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public void register(String username, String email, String passwordHash) {
        neo4j.write(tx -> {
            // nextId runs first because it makes concurrent registrations wait for each other. The
            // duplicate check below then also sees an account created a moment ago.
            long userId = neo4j.nextId(tx, Sequence.USER);
            boolean taken = tx.run("""
                    MATCH (u:AppUser)
                    WHERE toLower(u.email) = toLower($email) OR toLower(u.username) = toLower($username)
                    RETURN count(u) > 0 AS taken
                    """, Map.of("email", email, "username", username)).single().get("taken").asBoolean();
            if (taken) {
                throw new DuplicateUserException();
            }
            return tx.run("""
                    CREATE (:AppUser {userId: $userId, username: $username, email: $email, passwordHash: $passwordHash,
                        createdAt: $createdAt, isActive: true, appRole: 'USER'})
                    """, Map.of("userId", userId, "username", username, "email", email,
                    "passwordHash", passwordHash, "createdAt", Neo4jSupport.now())).consume();
        });
    }

    @Override
    public Optional<UserData> findActiveByEmail(String email) {
        return neo4j.read(tx -> tx.run("""
                MATCH (u:AppUser)
                WHERE toLower(u.email) = toLower($email) AND u.isActive = true
                RETURN u.userId AS userId, u.username AS username, u.email AS email,
                       u.passwordHash AS passwordHash, u.appRole AS appRole
                """, Map.of("email", email)).list(row -> new UserData(row.get("userId").asInt(),
                row.get("username").asString(), row.get("email").asString(), row.get("passwordHash").asString(),
                row.get("appRole").asString(), true))).stream().findFirst();
    }

    @Override
    public boolean deactivateByEmail(String email, int excludingUserId) {
        return neo4j.write(tx -> tx.run("""
                MATCH (u:AppUser)
                WHERE toLower(u.email) = toLower($email) AND u.isActive = true AND u.userId <> $excluded
                SET u.isActive = false
                RETURN count(u) AS n
                """, Map.of("email", email, "excluded", excludingUserId)).single().get("n").asLong() > 0);
    }
}
