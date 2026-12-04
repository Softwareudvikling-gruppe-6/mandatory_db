package dk.kea.mandatorydb.mongodb;

import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Indexes for the queries of the API. The migrator already creates movies.genres.name. */
@Component
@Profile("mongodb")
public class MongoIndexes implements InitializingBean {

    private final MongoSupport mongo;

    public MongoIndexes(MongoSupport mongo) {
        this.mongo = mongo;
    }

    @Override
    public void afterPropertiesSet() {
        var users = mongo.collection("users");
        var ci = MongoSupport.CASE_INSENSITIVE;
        // Login looks users up by email, and registration needs a unique email and username.
        users.createIndex(Indexes.ascending("email"), new IndexOptions().unique(true).collation(ci));
        users.createIndex(Indexes.ascending("username"), new IndexOptions().unique(true).collation(ci));
        // GET /reviews/{id} and GET /watchlists/{id} search inside arrays embedded in users.
        users.createIndex(Indexes.ascending("reviews.reviewId"));
        users.createIndex(Indexes.ascending("watchlists.watchlistId"));
        mongo.collection("awards").createIndex(Indexes.ascending("nominations.nominationId"));
        mongo.collection("movies").createIndex(Indexes.ascending("releaseDate"), new IndexOptions().collation(ci));
    }
}
