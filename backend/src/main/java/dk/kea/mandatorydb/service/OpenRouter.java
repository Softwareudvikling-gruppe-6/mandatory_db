package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class OpenRouter {
    public String movieDocuments() throws Exception {
        var mapper = new ObjectMapper();
        return complete(mapper, mapper.valueToTree(movieDocumentsRequest()));
    }

    public String biographies(List<?> people) throws Exception {
        var mapper = new ObjectMapper();
        return complete(mapper, mapper.valueToTree(biographyRequest(people)));
    }

    static Map<String, Object> movieDocumentsRequest() {
        return Map.of(
                "model", "openai/gpt-4o-mini",
                "messages", List.of(Map.of(
                        "role", "user",
                        "content", "Several real films, viewers, and people. Reuse the same ids and titles "
                                + "wherever they refer to each other. Some people have a nomination and some do not.")),
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "movie_documents",
                                "strict", true,
                                "schema", movieDocumentsSchema())));
    }

    static Map<String, Object> biographyRequest(List<?> people) {
        return Map.of(
                "model", "openai/gpt-4o-mini",
                "messages", List.of(
                        Map.of("role", "system", "content",
                                "Write a short biography for each person. Keep every field, and replace biography."),
                        Map.of("role", "user", "content", people)),
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "people",
                                "strict", true,
                                "schema", peopleSchema(people))));
    }

    /** Response shape read by {@code GenerateService}. This is not a MongoDB document. */
    static Map<String, Object> movieDocumentsSchema() {
        var movie = objectSchema(List.of("_id", "title", "description", "release_date", "runtime_minutes"), Map.of(
                "_id", type("integer"),
                "title", type("string"),
                "description", nullable("string"),
                "release_date", type("string"),
                "runtime_minutes", type("integer")));
        var watchlist = objectSchema(List.of("name", "description", "is_public"), Map.of(
                "name", type("string"),
                "description", nullable("string"),
                "is_public", type("boolean")));
        var user = objectSchema(List.of("username", "email", "password_hash", "is_active", "watchlists"), Map.of(
                "username", type("string"),
                "email", type("string"),
                "password_hash", type("string"),
                "is_active", type("boolean"),
                "watchlists", arrayOf(watchlist)));
        var credit = objectSchema(List.of("movie_id", "role_type"), Map.of(
                "movie_id", type("integer"),
                "role_type", Map.of("type", "string", "enum", List.of(
                        "DIRECTOR", "WRITER", "PRODUCER", "COMPOSER", "CINEMATOGRAPHER"))));
        var person = objectSchema(List.of("_id", "first_name", "last_name", "biography", "credits"), Map.of(
                "_id", type("integer"),
                "first_name", type("string"),
                "last_name", type("string"),
                "biography", type("string"),
                "credits", arrayOf(credit)));
        var nomination = objectSchema(
                List.of("movie_id", "person_id", "category", "award_year", "is_winner"), Map.of(
                        "movie_id", nullable("integer"),
                        "person_id", nullable("integer"),
                        "category", type("string"),
                        "award_year", type("integer"),
                        "is_winner", type("boolean")));
        var award = objectSchema(List.of("name", "organization", "nominations"), Map.of(
                "name", type("string"),
                "organization", type("string"),
                "nominations", arrayOf(nomination)));
        return objectSchema(List.of("movies", "users", "awards", "people"), Map.of(
                "movies", arrayOf(movie),
                "users", arrayOf(user),
                "awards", award,
                "people", arrayOf(person)));
    }

    /** Keys and value types shared by the person documents passed in. */
    static Map<String, Object> peopleSchema(List<?> people) {
        if (people.isEmpty()) {
            throw new IllegalStateException("No people");
        }
        var types = new LinkedHashMap<String, String>();
        var nullableFields = new LinkedHashSet<String>();
        LinkedHashSet<String> shared = null;
        for (Object person : people) {
            if (!(person instanceof Map<?, ?> fields)) {
                throw new IllegalStateException("A person document is missing");
            }
            var keys = new LinkedHashSet<String>();
            fields.forEach((key, value) -> {
                String name = String.valueOf(key);
                keys.add(name);
                if (value == null) {
                    nullableFields.add(name);
                    return;
                }
                String type = jsonType(name, value);
                String previous = types.putIfAbsent(name, type);
                if (previous != null && !previous.equals(type)) {
                    throw new IllegalStateException(name + " has both " + previous + " and " + type);
                }
            });
            if (shared == null) {
                shared = keys;
            } else {
                shared.retainAll(keys);
            }
        }
        if (shared == null || !shared.contains("_id") || !shared.contains("biography")) {
            throw new IllegalStateException("A person id or biography is missing");
        }
        var properties = new LinkedHashMap<String, Object>();
        var required = new ArrayList<String>();
        for (String name : shared) {
            String type = types.get(name);
            if (type == null) {
                continue;
            }
            required.add(name);
            properties.put(name, nullableFields.contains(name) ? nullable(type) : type(type));
        }
        if (!required.contains("_id") || !required.contains("biography")) {
            throw new IllegalStateException("A person id or biography is missing");
        }
        return objectSchema(List.of("people"), Map.of(
                "people", arrayOf(objectSchema(required, properties))));
    }

    private static String jsonType(String name, Object value) {
        if (value instanceof Integer || value instanceof Long) {
            return "integer";
        }
        if (value instanceof String) {
            return "string";
        }
        if (value instanceof Boolean) {
            return "boolean";
        }
        throw new IllegalStateException(name + " is a " + value.getClass().getName());
    }

    private static Map<String, Object> objectSchema(List<String> required, Map<String, Object> properties) {
        return Map.of(
                "type", "object",
                "additionalProperties", false,
                "required", required,
                "properties", properties);
    }

    private static Map<String, Object> arrayOf(Map<String, Object> items) {
        return Map.of("type", "array", "items", items);
    }

    private static Map<String, Object> type(String name) {
        return Map.of("type", name);
    }

    private static Map<String, Object> nullable(String name) {
        return Map.of("type", List.of(name, "null"));
    }

    private String complete(ObjectMapper mapper, JsonNode body) throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("https://openrouter.ai/api/v1/chat/completions"))
                .header("Authorization", "Bearer " + System.getenv("OPENROUTER_API_KEY"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) {
            throw new IllegalStateException(response.body());
        }
        return mapper.readTree(response.body()).at("/choices/0/message/content").asText();
    }
}
