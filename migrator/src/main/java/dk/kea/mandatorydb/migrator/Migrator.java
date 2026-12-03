package dk.kea.mandatorydb.migrator;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;

public final class Migrator {
    public static void main(String[] args) {
        if (args.length != 1 || !(args[0].equals("mongo") || args[0].equals("neo4j-check"))) {
            System.err.println("Usage: java -jar migrator.jar <mongo|neo4j-check>");
            System.exit(2);
        }
        String stage = "configuration";
        try {
            String jdbcUrl = required("SPRING_DATASOURCE_URL");
            String mysqlUser = required("SPRING_DATASOURCE_USERNAME");
            String mysqlPassword = required("SPRING_DATASOURCE_PASSWORD");
            stage = "MySQL snapshot";
            var snapshot = MySqlReader.read(jdbcUrl, mysqlUser, mysqlPassword);
            snapshot.forEach((table, rows) -> System.out.printf("%s: %d%n", table, rows.size()));

            if (args[0].equals("mongo")) {
                stage = "MongoDB ping";
                var mongo = new ConnectionString(required("SPRING_MONGODB_URI"));
                try (var client = MongoClients.create(mongo)) {
                    var database = client.getDatabase(mongo.getDatabase());
                    database.runCommand(new Document("ping", 1));
                    System.out.println("MongoDB ping OK");
                    stage = "MongoDB migration and verification";
                    MongoWriter.migrate(database, snapshot);
                }
                return;
            }

            stage = "Neo4j RETURN 1";
            String neo4jUri = required("NEO4J_URI");
            String neo4jUser = required("NEO4J_USER");
            String neo4jPassword = required("NEO4J_PASSWORD");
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
