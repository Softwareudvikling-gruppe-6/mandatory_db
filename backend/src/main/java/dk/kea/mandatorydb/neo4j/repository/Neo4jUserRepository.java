package dk.kea.mandatorydb.neo4j.repository;

import dk.kea.mandatorydb.neo4j.Neo4jNumericIdAllocator;
import dk.kea.mandatorydb.neo4j.model.UserNode;


import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.user.UserData;
import java.util.Optional;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
@Profile("neo4j")
public class Neo4jUserRepository implements UserRepository {

    private final Neo4jUserDbRepository userRepository;
    private final Neo4jNumericIdAllocator idAllocator;

    public Neo4jUserRepository(Neo4jUserDbRepository userRepository, Neo4jNumericIdAllocator idAllocator) {
        this.userRepository = userRepository;
        this.idAllocator = idAllocator;
    }

    @Override
    public void register(String username, String email, String passwordHash) {
        if (userRepository.findByEmail(email).isPresent()) {
            throw new DuplicateUserException();
        }
        int userId = idAllocator.next("user", "User", "userId");
        UserNode user = new UserNode();
        user.setUserId(userId);
        user.setUsername(username);
        user.setEmail(email);
        user.setEmailNormalized(email.toLowerCase(Locale.ROOT));
        user.setPasswordHash(passwordHash);
        user.setRole("USER");
        user.setActive(true);
        try {
            userRepository.save(user);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateUserException(exception);
        }
    }

    @Override
    public Optional<UserData> findActiveByEmail(String email) {
        return userRepository.findByEmailAndActiveTrue(email).map(Neo4jUserRepository::toUserData);
    }

    @Override
    public boolean deactivateByEmail(String email, int excludingUserId) {
        Optional<UserNode> user = userRepository.findByEmailAndActiveTrue(email);
        if (user.isEmpty() || user.get().getUserId() == excludingUserId) {
            return false;
        }
        user.get().setActive(false);
        userRepository.save(user.get());
        return true;
    }

    private static UserData toUserData(UserNode user) {
        return new UserData(user.getUserId(), user.getUsername(), user.getEmail(), user.getPasswordHash(),
                user.getRole(), Boolean.TRUE.equals(user.getActive()));
    }
}
