package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;

public interface MongoUserDbRepository extends MongoRepository<UserDocument, Integer> {

    @Query(value = "{ 'email': ?0, 'isActive': true }", collation = "{ 'locale': 'en', 'strength': 2 }")
    Optional<UserDocument> findActiveByEmail(String email);
}
