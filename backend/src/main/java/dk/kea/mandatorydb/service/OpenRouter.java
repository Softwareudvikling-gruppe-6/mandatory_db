package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.*;
import dk.kea.mandatorydb.mongodb.model.*;
import io.swagger.v3.oas.annotations.media.Schema;
import java.lang.reflect.*;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.util.*;
import org.springframework.data.annotation.Id;
import org.springframework.stereotype.Component;

@Component
public class OpenRouter {
    public static final String PLACEHOLDER_BIOGRAPHY = "Fictional film industry professional.";

    private static final Map<Class<?>, String> JSON_TYPES = Map.of(
            String.class, "string", Boolean.class, "boolean", boolean.class, "boolean",
            BigDecimal.class, "number", Integer.class, "integer", int.class, "integer",
            Long.class, "integer", long.class, "integer");

    public String movieDocuments() throws Exception {
        return complete("movie_documents", movieDocumentsSchema(), List.of(Map.of(
                "role", "user",
                "content", "Several real films, viewers, and people. Reuse the same ids and titles "
                        + "wherever they refer to each other. Some people have a nomination and some do not.")));
    }

    public List<PersonDocument> biographies(List<PersonDocument> people) throws Exception {
        String json = complete("people", peopleSchema(), List.of(
                Map.of("role", "system", "content",
                        "Write a short biography for each person. Keep every field, and replace biography."),
                Map.of("role", "user", "content", people)));
        return new ObjectMapper().readValue(json, People.class).people();
    }

    static Map<String, Object> movieDocumentsSchema() {
        return Map.of("type", "object", "additionalProperties", false,
                "required", List.of("movies", "users", "awards", "people"), "properties", Map.of(
                        "movies", array(MovieDocument.class), "users", array(UserDocument.class),
                        "awards", schema(AwardDocument.class), "people", array(PersonDocument.class)));
    }

    static Map<String, Object> peopleSchema() {
        return Map.of("type", "object", "additionalProperties", false, "required", List.of("people"),
                "properties", Map.of("people", array(PersonDocument.class)));
    }

    private String complete(String name, Map<String, Object> schema, List<?> messages) throws Exception {
        var mapper = new ObjectMapper();
        var body = Map.of("model", "openai/gpt-4o-mini", "messages", messages, "response_format", Map.of(
                "type", "json_schema", "json_schema", Map.of("name", name, "strict", true, "schema", schema)));
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("https://openrouter.ai/api/v1/chat/completions"))
                .header("Authorization", "Bearer " + System.getenv("OPENROUTER_API_KEY"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException(response.body());
        return mapper.readTree(response.body()).at("/choices/0/message/content").asText();
    }

    private static Map<String, Object> schema(Class<?> type) {
        var properties = new LinkedHashMap<String, Object>();
        for (RecordComponent component : type.getRecordComponents()) {
            properties.put(component.getName(), property(component));
        }
        return Map.of("type", "object", "additionalProperties", false,
                "required", new ArrayList<>(properties.keySet()), "properties", properties);
    }

    private static Map<String, Object> property(RecordComponent component) {
        Class<?> type = component.getType();
        if (type.isRecord()) {
            var nested = new LinkedHashMap<String, Object>(schema(type));
            nested.put("type", List.of("object", "null"));
            return nested;
        }
        if (List.class.isAssignableFrom(type)) {
            return Map.of("type", "array", "items", schema(item(component)));
        }
        var schema = new LinkedHashMap<String, Object>();
        String name = JSON_TYPES.get(type);
        if (name == null) throw new IllegalStateException(type.getName());
        boolean identifier = component.getAccessor().isAnnotationPresent(Id.class);
        schema.put("type", type.isPrimitive() || identifier ? name : List.of(name, "null"));
        Schema spec = component.getAccessor().getAnnotation(Schema.class);
        if (spec != null) {
            if (!spec.minimum().isEmpty()) schema.put("minimum", new BigDecimal(spec.minimum()));
            if (!spec.maximum().isEmpty()) schema.put("maximum", new BigDecimal(spec.maximum()));
            if (spec.minLength() > 0) schema.put("minLength", spec.minLength());
            if (spec.maxLength() < Integer.MAX_VALUE) schema.put("maxLength", spec.maxLength());
        }
        return schema;
    }

    private static Class<?> item(RecordComponent component) {
        if (component.getGenericType() instanceof ParameterizedType parameterized
                && parameterized.getActualTypeArguments()[0] instanceof Class<?> item && item.isRecord()) {
            return item;
        }
        throw new IllegalStateException(component.getName());
    }

    private static Map<String, Object> array(Class<?> type) {
        return Map.of("type", "array", "items", schema(type));
    }

    public record People(List<PersonDocument> people) {
    }

    public record Batch(List<MovieDocument> movies, List<UserDocument> users, AwardDocument awards,
                        List<PersonDocument> people) {
    }
}
