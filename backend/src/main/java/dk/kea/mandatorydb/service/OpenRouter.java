package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.annotation.JsonInclude;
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

    static ObjectSchema movieDocumentsSchema() {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("movies", array(MovieDocument.class));
        properties.put("users", array(UserDocument.class));
        properties.put("awards", schema(AwardDocument.class));
        properties.put("people", array(PersonDocument.class));
        var required = List.of("movies", "users", "awards", "people");
        return new ObjectSchema("object", false, required, properties);
    }

    static ObjectSchema peopleSchema() {
        var properties = new LinkedHashMap<String, Object>();
        properties.put("people", array(PersonDocument.class));
        return new ObjectSchema("object", false, List.of("people"), properties);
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

    private static ObjectSchema schema(Class<?> type) {
        var properties = new LinkedHashMap<String, Object>();
        for (RecordComponent component : type.getRecordComponents()) {
            properties.put(component.getName(), property(component));
        }
        var required = new ArrayList<>(properties.keySet());
        return new ObjectSchema("object", false, required, properties);
    }

    private static Object property(RecordComponent component) {
        if (component.getType().isRecord()) {
            return nullable(schema(component.getType()));
        }
        if (List.class.isAssignableFrom(component.getType())) {
            return arrayOf(schema(item(component)));
        }
        return value(component);
    }

    private static ObjectSchema nullable(ObjectSchema schema) {
        return new ObjectSchema(
                List.of("object", "null"),
                schema.additionalProperties(),
                schema.required(),
                schema.properties());
    }

    private static ArraySchema arrayOf(ObjectSchema items) {
        return new ArraySchema("array", items, 1);
    }

    private static ValueSchema value(RecordComponent component) {
        Class<?> type = component.getType();
        String name = JSON_TYPES.get(type);
        if (name == null) {
            throw new IllegalStateException(type.getName());
        }
        boolean identifier = component.getAccessor().isAnnotationPresent(Id.class);
        Object jsonType = List.of(name, "null");
        if (type.isPrimitive() || identifier) {
            jsonType = name;
        }
        Schema spec = component.getAccessor().getAnnotation(Schema.class);
        return constraints(jsonType, spec);
    }

    private static ValueSchema constraints(Object type, Schema spec) {
        BigDecimal minimum = null;
        BigDecimal maximum = null;
        Integer minLength = null;
        Integer maxLength = null;
        if (spec != null) {
            if (!spec.minimum().isEmpty()) {
                minimum = new BigDecimal(spec.minimum());
            }
            if (!spec.maximum().isEmpty()) {
                maximum = new BigDecimal(spec.maximum());
            }
            if (spec.minLength() > 0) {
                minLength = spec.minLength();
            }
            if (spec.maxLength() < Integer.MAX_VALUE) {
                maxLength = spec.maxLength();
            }
        }
        return new ValueSchema(type, minimum, maximum, minLength, maxLength);
    }

    private static Class<?> item(RecordComponent component) {
        if (component.getGenericType() instanceof ParameterizedType parameterized
                && parameterized.getActualTypeArguments()[0] instanceof Class<?> item
                && item.isRecord()) {
            return item;
        }
        throw new IllegalStateException(component.getName());
    }

    private static ArraySchema array(Class<?> type) {
        return arrayOf(schema(type));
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

    record ObjectSchema(Object type, boolean additionalProperties, List<String> required,
                        Map<String, Object> properties) {
    }

    record ArraySchema(String type, Object items, int minItems) {
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    record ValueSchema(Object type, BigDecimal minimum, BigDecimal maximum, Integer minLength,
                       Integer maxLength) {
    }
}
