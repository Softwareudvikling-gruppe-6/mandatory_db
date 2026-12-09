package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.victools.jsonschema.generator.FieldScope;
import com.github.victools.jsonschema.generator.Option;
import com.github.victools.jsonschema.generator.OptionPreset;
import com.github.victools.jsonschema.generator.SchemaGenerator;
import com.github.victools.jsonschema.generator.SchemaGeneratorConfigBuilder;
import com.github.victools.jsonschema.generator.SchemaVersion;
import com.github.victools.jsonschema.module.swagger2.Swagger2Module;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.Map;
import org.springframework.data.annotation.Id;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
public class OpenRouter {
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final TypeReference<Map<String, Object>> MAP = new TypeReference<>() {
    };
    private static final SchemaGenerator SCHEMAS = schemas();

    public String movieDocuments() throws Exception {
        String content = "Several real films, viewers, and people. Reuse the same ids and titles "
                + "wherever they refer to each other. "
                + "Some people have a nomination and some do not.";
        var messages = List.of(new Message("user", content));
        return complete("movie_documents", movieDocumentsSchema(), messages);
    }

    static Map<String, Object> movieDocumentsSchema() {
        return schema(Batch.class);
    }

    static Map<String, Object> peopleSchema() {
        return schema(People.class);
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
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException(response.body());
        return mapper.readTree(response.body()).at("/choices/0/message/content").asText();
    }

    private static Map<String, Object> schema(Class<?> type) {
        return JSON.readValue(SCHEMAS.generateSchema(type).toString(), MAP);
    }

    private static SchemaGenerator schemas() {
        var builder = new SchemaGeneratorConfigBuilder(
                SchemaVersion.DRAFT_2020_12, OptionPreset.PLAIN_JSON)
                .with(new Swagger2Module())
                .without(Option.SCHEMA_VERSION_INDICATOR)
                .with(Option.FORBIDDEN_ADDITIONAL_PROPERTIES_BY_DEFAULT)
                .with(Option.INLINE_ALL_SCHEMAS);
        // Member collection already follows bytecode order, which matches these records.
        builder.forTypesInGeneral().withPropertySorter((first, second) -> 0);
        builder.forFields()
                .withRequiredCheck(field -> true)
                .withNullableCheck(OpenRouter::nullable)
                .withArrayMinItemsResolver(OpenRouter::minItems);
        return new SchemaGenerator(builder.build());
    }

    // @Id stays a plain integer. Lists stay arrays. Other values may be null.
    private static Boolean nullable(FieldScope field) {
        if (field.isFakeContainerItemScope() || field.getType().isInstanceOf(List.class)) {
            return false;
        }
        if (field.getAnnotationConsideringFieldAndGetter(Id.class) != null) {
            return false;
        }
        return !field.getType().getErasedType().isPrimitive();
    }

    // Every list, including the top-level document arrays, has at least one item.
    private static Integer minItems(FieldScope field) {
        if (field.isFakeContainerItemScope() || !field.getType().isInstanceOf(List.class)) {
            return null;
        }
        return 1;
    }

    public record Batch(List<MovieDocument> movies, List<UserDocument> users, AwardDocument awards,
                        List<PersonDocument> people) {
    }

    record People(List<PersonDocument> people) {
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
