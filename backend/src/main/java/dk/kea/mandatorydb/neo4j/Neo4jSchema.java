package dk.kea.mandatorydb.neo4j;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Constraints and indexes the API needs in addition to the unique IDs the migrator creates.
 * IF NOT EXISTS makes it safe to run at every startup.
 */
@Component
@Profile("neo4j")
public class Neo4jSchema implements InitializingBean {

    private final Neo4jSupport neo4j;

    public Neo4jSchema(Neo4jSupport neo4j) {
        this.neo4j = neo4j;
    }

    @Override
    public void afterPropertiesSet() {
        schema("CREATE CONSTRAINT app_user_email IF NOT EXISTS FOR (u:AppUser) REQUIRE u.email IS UNIQUE");
        schema("CREATE CONSTRAINT app_user_username IF NOT EXISTS FOR (u:AppUser) REQUIRE u.username IS UNIQUE");
        // A rating is a relationship, so its ID needs a relationship property constraint.
        schema("CREATE CONSTRAINT rated_rating_id IF NOT EXISTS FOR ()-[r:RATED]-() REQUIRE r.ratingId IS UNIQUE");
        schema("CREATE CONSTRAINT id_sequence_name IF NOT EXISTS FOR (s:IdSequence) REQUIRE s.name IS UNIQUE");
        schema("CREATE INDEX movie_release_date IF NOT EXISTS FOR (m:Movie) ON (m.releaseDate)");
    }

    /** Schema changes cannot share a transaction with other statements. */
    private void schema(String statement) {
        neo4j.write(tx -> tx.run(statement).consume());
    }
}
