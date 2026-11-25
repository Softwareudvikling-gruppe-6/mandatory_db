package dk.kea.mandatorydb.mongodb.repository;

import dk.kea.mandatorydb.mongodb.MongoNumericIdAllocator;
import dk.kea.mandatorydb.mongodb.model.UserDocument;


import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.user.UserData;
import java.util.Optional;
import java.util.Locale;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Repository;

@Repository
@Profile("mongodb")
public class MongoUserRepository implements UserRepository {

    private final MongoUserDbRepository userRepository;
    private final MongoNumericIdAllocator idAllocator;
    private final MongoTemplate mongoTemplate;

    public MongoUserRepository(
            MongoUserDbRepository userRepository,
            MongoNumericIdAllocator idAllocator,
            MongoTemplate mongoTemplate) {
        this.userRepository = userRepository;
        this.idAllocator = idAllocator;
        this.mongoTemplate = mongoTemplate;
    }

    @Override
    public void register(String username, String email, String passwordHash) {
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateUserException();
        }
        UserDocument highest = userRepository.findFirstByOrderByUserIdDesc();
        int maxId = highest == null || highest.getUserId() == null ? 0 : highest.getUserId();
        UserDocument user = new UserDocument();
        user.setUserId(idAllocator.next("user", maxId));
        user.setUsername(username);
        user.setEmail(email);
        user.setEmailNormalized(normalizeEmail(email));
        user.setPasswordHash(passwordHash);
        user.setRole("USER");
        user.setActive(true);
        try {
            userRepository.save(user);
        } catch (DuplicateKeyException exception) {
            throw new DuplicateUserException(exception);
        }
    }

    @Override
    public Optional<UserData> findActiveByEmail(String email) {
        return userRepository.findByEmailNormalizedAndActiveTrue(normalizeEmail(email))
                .or(() -> userRepository.findByEmailIgnoreCaseAndActiveTrue(email))
                .map(MongoUserRepository::toUserData);
    }

    @Override
    public boolean deactivateByEmail(String email, int excludingUserId) {
        Optional<UserDocument> user = userRepository.findByEmailNormalizedAndActiveTrue(normalizeEmail(email))
                .or(() -> userRepository.findByEmailIgnoreCaseAndActiveTrue(email));
        if (user.isEmpty() || user.get().getUserId() == excludingUserId) {
            return false;
        }
        return mongoTemplate.updateFirst(
                Query.query(Criteria.where("userId").is(user.get().getUserId()).and("active").is(true)),
                new Update().set("active", false),
                UserDocument.class).getModifiedCount() > 0;
    }

    private static UserData toUserData(UserDocument user) {
        return new UserData(user.getUserId(), user.getUsername(), user.getEmail(),
                user.getPasswordHash(), user.getRole(), Boolean.TRUE.equals(user.getActive()));
    }

    private static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
