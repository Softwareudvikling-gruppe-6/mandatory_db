package dk.kea.mandatorydb.integration.nosql;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.Application;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Read-only: sends the same GET requests to the backend on MySQL, MongoDB and Neo4j
 * and checks that the JSON is the same. Needs MySQL, MongoDB and Neo4j with the data
 * from both migrators, as in docker-compose.integration.yml.
 */
@EnabledIfEnvironmentVariable(named = "RUN_CROSS_DB_TESTS", matches = "true")
class CrossDatabaseQueryIntegrationTest {

    private static final List<String> PROFILES = List.of("mysql", "mongodb", "neo4j");

    // 1: one cast credit, 182: six ratings, 166: no ratings (null average).
    private static final List<Integer> MOVIE_IDS = List.of(1, 182, 166);

    private static final ObjectMapper JSON = new ObjectMapper()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS);

    private static final List<ConfigurableApplicationContext> BACKENDS = new ArrayList<>();

    @BeforeAll
    static void startBackends() {
        for (var profile : PROFILES) {
            BACKENDS.add(new SpringApplicationBuilder(Application.class)
                    .profiles("demo-auth", profile)
                    .properties("server.port=0")
                    .run());
        }
    }

    @AfterAll
    static void stopBackends() {
        BACKENDS.forEach(ConfigurableApplicationContext::close);
    }

    @Test
    void sameQueriesReturnSameJson() throws Exception {
        var paths = new ArrayList<>(List.of("/movies"));
        for (int id : MOVIE_IDS) {
            paths.add("/movies/" + id + "/details");
            paths.add("/movies/" + id + "/average-rating");
            paths.add("/movies/" + id + "/cast");
        }

        var differences = new ArrayList<String>();
        try (var client = HttpClient.newHttpClient()) {
            for (var path : paths) {
                var responses = new ArrayList<JsonNode>();
                for (var backend : BACKENDS) {
                    responses.add(get(client, backend, path));
                }
                diff("GET " + path + " ", responses, differences);
                if (!responses.stream().allMatch(response -> response.path("status").asInt() == 200)) {
                    differences.add("GET " + path + " did not return 200 on every database");
                }
            }
        }

        assertThat(differences)
                .as("Fields that differ (%s)", String.join(" / ", PROFILES))
                .isEmpty();
    }

    /** The response as {"status": ..., "body": ...}, so the status code is compared too. */
    private static JsonNode get(HttpClient client, ConfigurableApplicationContext backend, String path)
            throws Exception {
        var port = backend.getEnvironment().getProperty("local.server.port");
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).build();
        var response = client.send(request, BodyHandlers.ofString());

        var result = JSON.createObjectNode().put("status", response.statusCode());
        result.set("body", JSON.readTree(response.body()));
        return result;
    }

    /** Walks the three JSON trees together and records each leaf that is not equal in all of them. */
    private static void diff(String path, List<JsonNode> values, List<String> differences) {
        if (values.stream().allMatch(JsonNode::isObject)) {
            var names = new LinkedHashSet<String>();
            values.forEach(value -> value.fieldNames().forEachRemaining(names::add));
            for (var name : names) {
                diff(path + "." + name, values.stream().map(value -> value.path(name)).toList(), differences);
            }
        } else if (values.stream().allMatch(JsonNode::isArray)) {
            int size = values.stream().mapToInt(JsonNode::size).max().orElse(0);
            for (int i = 0; i < size; i++) {
                int index = i;
                diff(path + "[" + i + "]", values.stream().map(value -> value.path(index)).toList(), differences);
            }
        } else if (!values.stream().allMatch(value -> equal(values.getFirst(), value))) {
            var shown = values.stream().map(value -> value.isMissingNode() ? "<missing>" : value.toString()).toList();
            differences.add(path + ": " + String.join(" / ", shown));
        }
    }

    /** JSON equality, with numbers compared by value so 7.5 equals 7.50. */
    private static boolean equal(JsonNode a, JsonNode b) {
        return a.isNumber() && b.isNumber()
                ? a.decimalValue().compareTo(b.decimalValue()) == 0
                : a.equals(b);
    }
}
