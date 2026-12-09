package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.*;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import io.swagger.v3.oas.annotations.media.Schema;
import java.lang.reflect.Field;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.*;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.stereotype.Component;

@Component
public class OpenRouter {
    public String movieDocuments() throws Exception {
        return complete("movie_documents", movieDocumentsSchema(), List.of(Map.of(
                "role", "user",
                "content", "Several real films, viewers, and people. Reuse the same ids and titles "
                        + "wherever they refer to each other. Some people have a nomination and some do not.")));
    }

    public List<PersonDocument> biographies(List<PersonDocument> people) throws Exception {
        return new ObjectMapper().readValue(complete("people", peopleSchema(), List.of(
                Map.of("role", "system", "content",
                        "Write a short biography for each person. Keep every field, and replace biography."),
                Map.of("role", "user", "content", people))), People.class).people();
    }

    private String complete(String name, Map<String, Object> schema, List<?> messages) throws Exception {
        var mapper = new ObjectMapper();
        var body = Map.of("model", "openai/gpt-4o-mini", "messages", messages, "response_format", Map.of(
                "type", "json_schema", "json_schema", Map.of(
                        "name", name, "strict", true, "schema", schema)));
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

    public static final String PLACEHOLDER_BIOGRAPHY = "Fictional film industry professional.";

    private static final Map<Class<?>, String> JSON_TYPES = Map.of(
            String.class, "string", Boolean.class, "boolean", boolean.class, "boolean",
            BigDecimal.class, "number", Integer.class, "integer", int.class, "integer",
            Long.class, "integer", long.class, "integer");

    static Map<String, Object> movieDocumentsSchema() {
        return object(List.of("movies", "users", "awards", "people"), Map.of(
                "movies", array(MovieDocument.class), "users", array(UserDocument.class),
                "awards", schema(AwardDocument.class), "people", array(PersonDocument.class)));
    }

    static Map<String, Object> peopleSchema() {
        return object(List.of("people"), Map.of("people", array(PersonDocument.class)));
    }

    private static Map<String, Object> schema(Class<?> type) {
        var properties = new LinkedHashMap<String, Object>();
        var required = new ArrayList<String>();
        for (RecordComponent component : type.getRecordComponents()) {
            required.add(component.getName());
            properties.put(component.getName(), property(component));
        }
        return object(required, properties);
    }

    private static Map<String, Object> property(RecordComponent component) {
        Class<?> type = component.getType();
        var schema = new LinkedHashMap<String, Object>();
        if (type.isRecord()) {
            schema.putAll(schema(type));
            schema.put("type", List.of("object", "null"));
        } else if (List.class.isAssignableFrom(type)) {
            schema.put("type", "array");
            schema.put("items", schema(item(component)));
        } else {
            String name = JSON_TYPES.get(type);
            Field declared = field(component);
            schema.put("type", type.isPrimitive() || declared.isAnnotationPresent(Id.class)
                    ? name : List.of(name, "null"));
            Schema spec = declared.getAnnotation(Schema.class);
            if (spec != null && !spec.minimum().isEmpty()) {
                schema.put("minimum", new BigDecimal(spec.minimum()));
            }
            if (spec != null && !spec.maximum().isEmpty()) {
                schema.put("maximum", new BigDecimal(spec.maximum()));
            }
            if (spec != null && spec.minLength() > 0) {
                schema.put("minLength", spec.minLength());
            }
            if (spec != null && spec.maxLength() < Integer.MAX_VALUE) {
                schema.put("maxLength", spec.maxLength());
            }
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

    private static Field field(RecordComponent component) {
        try {
            return component.getDeclaringRecord().getDeclaredField(component.getName());
        } catch (NoSuchFieldException exception) {
            throw new IllegalStateException(component.getName(), exception);
        }
    }

    private static Map<String, Object> object(List<String> required, Map<String, Object> properties) {
        return Map.of("type", "object", "additionalProperties", false,
                "required", required, "properties", properties);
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
