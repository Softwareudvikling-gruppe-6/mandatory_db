package dk.kea.mandatorydb.mongodb;

import static com.mongodb.client.model.Filters.eq;

import com.mongodb.client.ClientSession;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import com.mongodb.client.model.Accumulators;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Collation;
import com.mongodb.client.model.CollationStrength;
import com.mongodb.client.model.FindOneAndUpdateOptions;
import com.mongodb.client.model.ReturnDocument;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.bson.Document;
import org.bson.conversions.Bson;
import org.springframework.context.annotation.Profile;
import org.springframework.data.mongodb.MongoDatabaseFactory;
import org.springframework.data.mongodb.core.convert.MongoConverter;
import org.springframework.stereotype.Component;

/**
 * Shared helpers for the Mongo repositories. Gives access to the collections, runs driver
 * transactions, hands out numeric IDs from id_sequences and converts between the model records and
 * BSON documents.
 */
@Component
@Profile("mongodb")
public class MongoSupport {

    public static final Collation CASE_INSENSITIVE = Collation.builder()
            .locale("en").collationStrength(CollationStrength.SECONDARY).build();

    private final MongoClient client;
    private final MongoDatabase database;
    private final MongoConverter converter;

    public MongoSupport(MongoClient client, MongoDatabaseFactory factory, MongoConverter converter) {
        this.client = client;
        this.database = factory.getMongoDatabase();
        this.converter = converter;
    }

    public MongoCollection<Document> collection(String name) {
        return database.getCollection(name);
    }

    /** Maps a stored document, or an element of an embedded array, to one of the classes in mongodb.model. */
    public <T> T read(Class<T> type, Document document) {
        return document == null ? null : converter.read(type, document);
    }

    /**
     * The BSON for a model object, ready to insert or push into an array. Spring Data adds a _class
     * field with the Java class name, which the migrator's documents do not have, so it is removed.
     */
    public Document document(Object model) {
        Document document = new Document();
        converter.write(model, document);
        document.remove("_class");
        return document;
    }

    /**
     * Runs the body in one transaction. Ratings and reviews are stored on both the movie and the user,
     * and both copies must change together.
     */
    public <T> T transaction(Function<ClientSession, T> body) {
        try (ClientSession session = client.startSession()) {
            return session.withTransaction(() -> body.apply(session));
        }
    }

    /**
     * Next numeric ID, like AUTO_INCREMENT. The counter in id_sequences always continues after the
     * highest stored ID, so new IDs never collide with imported ones. field is "_id" or a path into an
     * array, for example "ratings.ratingId".
     */
    public long nextId(String sequence, String collection, String field) {
        List<Bson> pipeline = new ArrayList<>();
        int dot = field.indexOf('.');
        if (dot > 0) {
            pipeline.add(Aggregates.unwind("$" + field.substring(0, dot)));
        }
        pipeline.add(Aggregates.group(null, Accumulators.max("highest", "$" + field)));
        Document row = collection(collection).aggregate(pipeline).first();
        long highest = row == null || row.get("highest") == null ? 0 : row.get("highest", Number.class).longValue();

        Document update = new Document("$set", new Document("value", new Document("$add", List.of(
                new Document("$max", List.of(new Document("$ifNull", List.of("$value", 0)), highest)), 1))));
        return collection("id_sequences").findOneAndUpdate(eq("_id", sequence), List.of(update),
                new FindOneAndUpdateOptions().upsert(true).returnDocument(ReturnDocument.AFTER))
                .get("value", Number.class).longValue();
    }

    /** Same timestamp format as the migrator, UTC with whole seconds. */
    public static String now() {
        return LocalDateTime.now(Clock.systemUTC()).truncatedTo(ChronoUnit.SECONDS)
                .format(DateTimeFormatter.ISO_LOCAL_DATE_TIME);
    }

    public static LocalDateTime time(String stored) {
        return stored == null ? null : LocalDateTime.parse(stored);
    }
}
