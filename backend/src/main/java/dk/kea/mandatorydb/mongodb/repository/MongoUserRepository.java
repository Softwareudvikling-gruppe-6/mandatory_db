package dk.kea.mandatorydb.mongodb.repository;

import static com.mongodb.client.model.Filters.and;
import static com.mongodb.client.model.Filters.eq;
import static com.mongodb.client.model.Filters.ne;
import static com.mongodb.client.model.Updates.set;

import com.mongodb.ErrorCategory;
import com.mongodb.MongoWriteException;
import com.mongodb.client.model.UpdateOptions;
import dk.kea.mandatorydb.exception.DuplicateUserException;
import dk.kea.mandatorydb.mongodb.MongoSupport;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import dk.kea.mandatorydb.repository.UserRepository;
import dk.kea.mandatorydb.user.UserData;
import java.util.List;
import java.util.Optional;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Repository;

/**
 * The unique indexes on username and email in MongoIndexes reject duplicate accounts, also when two
 * registrations arrive at the same time.
 */
@Repository
@Profile("mongodb")
public class MongoUserRepository implements UserRepository {

    private final MongoUserDbRepository userRepository;
    private final MongoSupport mongo;

    public MongoUserRepository(MongoUserDbRepository userRepository, MongoSupport mongo) {
        this.userRepository = userRepository;
        this.mongo = mongo;
    }

    @Override
    public void register(String username, String email, String passwordHash) {
        int userId = (int) mongo.nextId("user", "users", "_id");
        var user = new UserDocument(userId, username, email, passwordHash, MongoSupport.now(), true, "USER",
                List.of(), List.of(), List.of());
        try {
            mongo.collection("users").insertOne(mongo.document(user));
        } catch (MongoWriteException exception) {
            if (exception.getError().getCategory() == ErrorCategory.DUPLICATE_KEY) {
                throw new DuplicateUserException(exception);
            }
            throw exception;
        }
    }

    @Override
    public Optional<UserData> findActiveByEmail(String email) {
        return userRepository.findActiveByEmail(email).map(MongoUserRepository::toUserData);
    }

    @Override
    public boolean deactivateByEmail(String email, int excludingUserId) {
        return mongo.collection("users").updateOne(
                and(eq("email", email), eq("isActive", true), ne("_id", excludingUserId)),
                set("isActive", false),
                new UpdateOptions().collation(MongoSupport.CASE_INSENSITIVE)).getModifiedCount() > 0;
    }

    private static UserData toUserData(UserDocument user) {
        return new UserData(user.userId(), user.username(), user.email(), user.passwordHash(), user.appRole(),
                Boolean.TRUE.equals(user.isActive()));
    }
}
