package dk.kea.mandatorydb.migrator;

import java.util.List;
import java.util.Map;

import com.mongodb.ConnectionString;
import com.mongodb.client.MongoClients;
import org.bson.Document;
import org.neo4j.driver.AuthTokens;
import org.neo4j.driver.GraphDatabase;

public final class Migrator {
    public static void main(String[] args) {
        if (args.length != 1 || !(args[0].equals("mongo") || args[0].equals("neo4j"))) {
            System.err.println("Usage: java -jar migrator.jar <mongo|neo4j>");
            System.exit(2);
        }
        String stage = "configuration";
        try {
            String jdbcUrl = required("SPRING_DATASOURCE_URL");
            String mysqlUser = required("SPRING_DATASOURCE_USERNAME");
            String mysqlPassword = required("SPRING_DATASOURCE_PASSWORD");
            stage = "MySQL snapshot";
            System.out.println("Reading MySQL");
            System.out.flush();
            Map<String, List<Map<String, Object>>> snapshot = MySqlReader.read(jdbcUrl, mysqlUser, mysqlPassword);
            int mysqlRows = 0;
            for (String table : snapshot.keySet()) {
                List<Map<String, Object>> rows = snapshot.get(table);
                int count = rows.size();
                mysqlRows = mysqlRows + count;
                System.out.println("MySQL " + table + ": " + count);
            }
            System.out.println("MySQL rows read: " + mysqlRows);
            System.out.flush();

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

            stage = "Neo4j migration and verification";
            String neo4jUri = required("NEO4J_URI");
            String neo4jUser = required("NEO4J_USER");
            String neo4jPassword = required("NEO4J_PASSWORD");
            try (var driver = GraphDatabase.driver(neo4jUri, AuthTokens.basic(neo4jUser, neo4jPassword));
                 var session = driver.session()) {
                Neo4jWriter.migrate(session, snapshot);
            }
        } catch (Exception e) {
            // Driver exception messages can contain connection strings or account details.
            System.err.printf("Migration failed during %s (%s)%n", stage, e.getClass().getSimpleName());
            System.err.println("No rows were verified.");
            System.err.flush();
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
