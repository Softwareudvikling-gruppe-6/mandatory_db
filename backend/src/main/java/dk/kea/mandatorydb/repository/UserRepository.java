package dk.kea.mandatorydb.repository;

import java.util.Optional;

import dk.kea.mandatorydb.user.UserData;

public interface UserRepository {

    void register(String username, String email, String passwordHash);

    Optional<UserData> findActiveByEmail(String email);

    boolean deactivateByEmail(String email, int excludingUserId);
}
