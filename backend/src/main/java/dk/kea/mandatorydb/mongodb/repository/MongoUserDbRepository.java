package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface MongoUserDbRepository extends MongoRepository<UserDocument, String> {

    Optional<UserDocument> findByEmailNormalizedAndActiveTrue(String emailNormalized);

    Optional<UserDocument> findByEmailIgnoreCaseAndActiveTrue(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<UserDocument> findByUsername(String username);

    UserDocument findFirstByOrderByUserIdDesc();
}
