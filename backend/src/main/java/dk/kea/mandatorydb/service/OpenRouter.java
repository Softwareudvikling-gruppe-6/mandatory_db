package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.media.Schema;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.annotation.Id;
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
                                "schema", peopleSchema())));
    }

    static Map<String, Object> movieDocumentsSchema() {
        return objectSchema(List.of("movies", "users", "awards", "people"), Map.of(
                "movies", arrayOf(documentSchema(MovieDocument.class)),
                "users", arrayOf(documentSchema(UserDocument.class)),
                "awards", documentSchema(AwardDocument.class),
                "people", arrayOf(documentSchema(PersonDocument.class))));
    }

    static Map<String, Object> peopleSchema() {
        return objectSchema(List.of("people"), Map.of("people", arrayOf(documentSchema(PersonDocument.class))));
    }

    private static Map<String, Object> documentSchema(Class<?> type) {
        var properties = new LinkedHashMap<String, Object>();
        var required = new ArrayList<String>();
        for (RecordComponent component : type.getRecordComponents()) {
            boolean id = id(type, component);
            String name = id ? "_id" : component.getName();
            required.add(name);
            properties.put(name, propertySchema(component, id));
        }
        return objectSchema(required, properties);
    }

    private static boolean id(Class<?> type, RecordComponent component) {
        try {
            return type.getDeclaredField(component.getName()).getAnnotation(Id.class) != null;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(component.getName(), e);
        }
    }

    private static Map<String, Object> propertySchema(RecordComponent component, boolean id) {
        Class<?> type = component.getType();
        Map<String, Object> schema;
        if (type == Integer.class || type == int.class || type == Long.class || type == long.class) {
            schema = new LinkedHashMap<>(id || type.isPrimitive() ? type("integer") : nullable("integer"));
        } else if (type == String.class) {
            schema = new LinkedHashMap<>(nullable("string"));
        } else if (type == Boolean.class || type == boolean.class) {
            schema = new LinkedHashMap<>(type.isPrimitive() ? type("boolean") : nullable("boolean"));
        } else if (type == BigDecimal.class) {
            schema = new LinkedHashMap<>(nullable("number"));
        } else if (type.isRecord()) {
            schema = new LinkedHashMap<>(documentSchema(type));
            schema.put("type", List.of("object", "null"));
        } else if (List.class.isAssignableFrom(type)) {
            schema = new LinkedHashMap<>(arrayOf(itemSchema(component)));
        } else {
            throw new IllegalStateException(type.getName());
        }
        bounds(schema, component);
        return schema;
    }

    private static void bounds(Map<String, Object> schema, RecordComponent component) {
        Schema spec;
        try {
            spec = component.getDeclaringRecord().getDeclaredField(component.getName()).getAnnotation(Schema.class);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(component.getName(), e);
        }
        if (spec == null) {
            return;
        }
        if (!spec.minimum().isEmpty()) {
            schema.put("minimum", new BigDecimal(spec.minimum()));
        }
        if (!spec.maximum().isEmpty()) {
            schema.put("maximum", new BigDecimal(spec.maximum()));
        }
        if (spec.minLength() > 0) {
            schema.put("minLength", spec.minLength());
        }
        if (spec.maxLength() < Integer.MAX_VALUE) {
            schema.put("maxLength", spec.maxLength());
        }
    }

    private static Map<String, Object> itemSchema(RecordComponent component) {
        if (component.getGenericType() instanceof ParameterizedType parameterized
                && parameterized.getActualTypeArguments()[0] instanceof Class<?> item && item.isRecord()) {
            return documentSchema(item);
        }
        throw new IllegalStateException(component.getName());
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
