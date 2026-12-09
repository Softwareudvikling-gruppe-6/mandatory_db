package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import io.swagger.v3.oas.annotations.media.Schema;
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
    private static final Map<Class<?>, String> JSON_TYPES = Map.of(
            String.class, "string",
            Boolean.class, "boolean",
            boolean.class, "boolean",
            BigDecimal.class, "number",
            Integer.class, "integer",
            int.class, "integer",
            Long.class, "integer",
            long.class, "integer");

    public String movieDocuments() throws Exception {
        String content = "Several real films, viewers, and people. Reuse the same ids and titles "
                + "wherever they refer to each other. "
                + "Some people have a nomination and some do not.";
        var messages = List.of(new Message("user", content));
        return complete("movie_documents", movieDocumentsSchema(), messages);
    }

    static Map<String, Object> movieDocumentsSchema() {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("movies", array(MovieDocument.class));
        properties.put("users", array(UserDocument.class));
        properties.put("awards", schema(AwardDocument.class));
        properties.put("people", array(PersonDocument.class));
        var required = List.of("movies", "users", "awards", "people");
        var schema = new LinkedHashMap<String, Object>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("required", required);
        schema.put("properties", properties);
        return schema;
    }

    static Map<String, Object> peopleSchema() {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("people", array(PersonDocument.class));
        var required = List.of("people");
        var schema = new LinkedHashMap<String, Object>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("required", required);
        schema.put("properties", properties);
        return schema;
    }

    private String complete(String name, Object schema, List<Message> messages) throws Exception {
        var mapper = new ObjectMapper();
        var jsonSchema = new JsonSchema(name, true, schema);
        var responseFormat = new ResponseFormat("json_schema", jsonSchema);
        var body = new Completion("openai/gpt-4o-mini", messages, responseFormat);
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
        var required = new ArrayList<>(properties.keySet());
        var schema = new LinkedHashMap<String, Object>();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        schema.put("required", required);
        schema.put("properties", properties);
        return schema;
    }

    private static Map<String, Object> property(RecordComponent component) {
        if (component.getType().isRecord()) {
            var schema = new LinkedHashMap<String, Object>(schema(component.getType()));
            schema.put("type", List.of("object", "null"));
            return schema;
        }
        if (List.class.isAssignableFrom(component.getType())) {
            var items = schema(item(component));
            var schema = new LinkedHashMap<String, Object>();
            schema.put("type", "array");
            schema.put("items", items);
            schema.put("minItems", 1);
            return schema;
        }
        Class<?> type = component.getType();
        String name = JSON_TYPES.get(type);
        if (name == null) {
            throw new IllegalStateException(type.getName());
        }
        boolean identifier = component.getAccessor().isAnnotationPresent(Id.class);
        var schema = new LinkedHashMap<String, Object>();
        if (type.isPrimitive() || identifier) {
            schema.put("type", name);
        } else {
            schema.put("type", List.of(name, "null"));
        }
        Schema spec = component.getAccessor().getAnnotation(Schema.class);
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
        return schema;
    }

    private static Class<?> item(RecordComponent component) {
        if (component.getGenericType() instanceof ParameterizedType parameterized
                && parameterized.getActualTypeArguments()[0] instanceof Class<?> item
                && item.isRecord()) {
            return item;
        }
        throw new IllegalStateException(component.getName());
    }

    private static Map<String, Object> array(Class<?> type) {
        var items = schema(type);
        var schema = new LinkedHashMap<String, Object>();
        schema.put("type", "array");
        schema.put("items", items);
        schema.put("minItems", 1);
        return schema;
    }

    public record Batch(List<MovieDocument> movies, List<UserDocument> users, AwardDocument awards,
                        List<PersonDocument> people) {
    }

    record Message(String role, String content) {
    }

    record Completion(String model, List<Message> messages, ResponseFormat response_format) {
    }

    record ResponseFormat(String type, JsonSchema json_schema) {
    }

    record JsonSchema(String name, boolean strict, Object schema) {
    }
}
