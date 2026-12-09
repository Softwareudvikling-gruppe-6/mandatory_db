package dk.kea.mandatorydb.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.AwardDocument;
import dk.kea.mandatorydb.mongodb.model.MovieDocument;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
import dk.kea.mandatorydb.mongodb.model.UserDocument;
import java.lang.reflect.RecordComponent;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.annotation.Id;

/** Tests that the schema stays up to date with the document records. */
class OpenRouterSchemaTest {
    @Test
    void schemaMatchesTheDocumentRecords() throws Exception {
        JsonNode schema = new ObjectMapper().valueToTree(OpenRouter.movieDocumentsSchema());
        assertFields(schema.at("/properties/movies/items"), MovieDocument.class);
        assertFields(schema.at("/properties/users/items"), UserDocument.class);
        assertFields(schema.at("/properties/people/items"), PersonDocument.class);
        assertFields(schema.at("/properties/awards"), AwardDocument.class);
        assertFields(new ObjectMapper().valueToTree(OpenRouter.peopleSchema())
                .at("/properties/people/items"), PersonDocument.class);
        assertThat(schema.at("/properties/movies/items/properties/title/minLength").asInt()).isEqualTo(1);
        assertThat(schema.at("/properties/movies/items/properties/title/maxLength").asInt()).isEqualTo(200);
        assertThat(schema.at("/properties/movies/items/properties/title/minimum").isMissingNode())
                .isTrue();
        assertThat(schema.at("/properties/movies/items/properties/description/minLength")
                .isMissingNode()).isTrue();
        assertThat(schema.at("/properties/movies/items/properties/runtimeMinutes/minimum").asInt()).isEqualTo(1);
        assertThat(schema.at("/properties/movies/items/properties/ratings/items/properties/score/minimum")
                .decimalValue()).isEqualByComparingTo("1.0");
        assertThat(schema.at("/properties/movies/items/properties/ratings/items/properties/score/maximum")
                .decimalValue()).isEqualByComparingTo("10.0");
        assertThat(schema.at("/properties/awards/properties/nominations/items/properties/awardYear/minimum").asInt())
                .isEqualTo(1900);
        assertThat(schema.at("/properties/awards/properties/nominations/items/properties/awardYear/maximum").asInt())
                .isEqualTo(2100);
        assertThat(schema.at("/properties/movies/items/properties/crew/items/properties/person/properties/firstName/type")
                .get(0).asText()).isEqualTo("string");
    }

    @Test
    void listsAreObjectsWithAtLeastOneItem() {
        var mapper = new ObjectMapper();
        assertLists(mapper.valueToTree(OpenRouter.movieDocumentsSchema()));
        assertLists(mapper.valueToTree(OpenRouter.peopleSchema()));
    }

    @Test
    void completionRequestUsesStrictJsonSchema() throws Exception {
        var schema = Map.<String, Object>of("type", "object");
        var responseFormat = new OpenRouter.ResponseFormat("json_schema",
                new OpenRouter.JsonSchema("movie_documents", true, schema));
        var body = new OpenRouter.Completion("openai/gpt-4o-mini",
                List.of(new OpenRouter.Message("user", "Several real films")), responseFormat);
        JsonNode json = new ObjectMapper().valueToTree(body);
        assertThat(json.get("model").asText()).isEqualTo("openai/gpt-4o-mini");
        assertThat(json.at("/messages/0/role").asText()).isEqualTo("user");
        assertThat(json.at("/response_format/type").asText()).isEqualTo("json_schema");
        assertThat(json.at("/response_format/json_schema/strict").asBoolean()).isTrue();
        assertThat(json.at("/response_format/json_schema/schema/type").asText()).isEqualTo("object");
    }

    private static void assertFields(JsonNode schema, Class<?> type) throws Exception {
        var names = new ArrayList<String>();
        for (RecordComponent component : type.getRecordComponents()) {
            names.add(component.getName());
            if (type.getDeclaredField(component.getName()).getAnnotation(Id.class) != null) {
                assertThat(schema.at("/properties/" + component.getName() + "/type").asText()).isEqualTo("integer");
            }
        }
        assertThat(schema.get("required")).extracting(JsonNode::asText).containsExactlyElementsOf(names);
        assertThat(schema.get("properties").size()).isEqualTo(names.size());
    }

    private static void assertLists(JsonNode node) {
        if (node.isArray()) {
            node.forEach(OpenRouterSchemaTest::assertLists);
            return;
        }
        if (!node.isObject()) {
            return;
        }
        if ("array".equals(node.path("type").asText())) {
            JsonNode items = node.path("items");
            assertThat(items.isObject()).isTrue();
            assertThat(items.path("type").asText()).isEqualTo("object");
            assertThat(items.path("properties").isObject()).isTrue();
            assertThat(node.path("minItems").isIntegralNumber()).isTrue();
            assertThat(node.path("minItems").intValue()).isEqualTo(1);
        }
        node.forEach(OpenRouterSchemaTest::assertLists);
    }
}
