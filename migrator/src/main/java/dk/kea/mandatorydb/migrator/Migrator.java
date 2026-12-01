package dk.kea.mandatorydb.migrator;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;

public final class Migrator {
    public static void main(String[] args) {
        String stage = "configuration";
        try {
            String jdbcUrl = required("SPRING_DATASOURCE_URL");
            String mysqlUser = required("SPRING_DATASOURCE_USERNAME");
            String mysqlPassword = required("SPRING_DATASOURCE_PASSWORD");
            String mongoUri = required("SPRING_MONGODB_URI");
            String neo4jUri = required("NEO4J_URI");
            String neo4jUser = required("NEO4J_USER");
            String neo4jPassword = required("NEO4J_PASSWORD");

            stage = "MySQL snapshot";
            var snapshot = MySqlReader.read(jdbcUrl, mysqlUser, mysqlPassword);
            snapshot.forEach((table, rows) -> System.out.printf("%s: %d%n", table, rows.size()));

            stage = "MongoDB ping";
            var mongo = new ConnectionString(mongoUri);
            try (var client = MongoClients.create(mongo)) {
                client.getDatabase(mongo.getDatabase()).runCommand(new Document("ping", 1));
            }
            System.out.println("MongoDB ping OK");

            stage = "Neo4j RETURN 1";
            try (var driver = GraphDatabase.driver(neo4jUri, AuthTokens.basic(neo4jUser, neo4jPassword));
                 var session = driver.session()) {
                if (session.run("RETURN 1").single().get(0).asInt() != 1) {
                    throw new IllegalStateException("Unexpected query result");
                }
            }
            System.out.println("Neo4j RETURN 1 OK");
        } catch (Exception e) {
            // Driver exception messages can contain connection strings or account details.
            System.err.printf("Migration failed during %s (%s)%n", stage, e.getClass().getSimpleName());
            System.exit(1);
        }
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) {
            System.err.println("Missing environment variable " + key);
            throw new IllegalArgumentException();
        }
        return value;
    }
}
