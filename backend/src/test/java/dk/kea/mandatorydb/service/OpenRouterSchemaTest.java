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

/** Tests that the schema stays up to date with the document records. */
class OpenRouterSchemaTest {
    @Test
    void schemaMatchesTheDocumentRecords() {
        JsonNode schema = new ObjectMapper().valueToTree(OpenRouter.movieDocumentsSchema());
        assertFields(schema, OpenRouter.Batch.class);
        assertFields(schema.at("/properties/movies/items"), MovieDocument.class);
        assertFields(schema.at("/properties/users/items"), UserDocument.class);
        assertFields(schema.at("/properties/people/items"), PersonDocument.class);
        assertFields(schema.at("/properties/awards"), AwardDocument.class);
        assertObjects(schema);
        assertThat(schema.get("$schema")).isNull();
        assertThat(schema.findValue("$ref")).isNull();
        assertThat(schema.findValue("$defs")).isNull();

        JsonNode movie = schema.at("/properties/movies/items/properties");
        assertThat(movie.at("/title/minLength").asInt()).isEqualTo(1);
        assertThat(movie.at("/title/maxLength").asInt()).isEqualTo(200);
        assertThat(movie.at("/title/minimum").isMissingNode()).isTrue();
        assertThat(movie.at("/description/minLength").isMissingNode()).isTrue();
        assertThat(movie.at("/runtimeMinutes/minimum").asInt()).isEqualTo(1);
        JsonNode movieScore = movie.at("/ratings/items/properties/score");
        assertThat(movieScore.at("/minimum").decimalValue()).isEqualByComparingTo("1.0");
        assertThat(movieScore.at("/maximum").decimalValue()).isEqualByComparingTo("10.0");
        JsonNode movieNomination = movie.at("/awards/items/properties");
        assertThat(movieNomination.at("/category/minLength").asInt()).isEqualTo(1);
        assertThat(movieNomination.at("/category/maxLength").asInt()).isEqualTo(150);
        assertThat(movieNomination.at("/awardYear/minimum").asInt()).isEqualTo(1900);
        assertThat(movieNomination.at("/awardYear/maximum").asInt()).isEqualTo(2100);

        JsonNode awardNomination = schema.at(
                "/properties/awards/properties/nominations/items/properties");
        assertThat(awardNomination.at("/category/minLength").asInt()).isEqualTo(1);
        assertThat(awardNomination.at("/category/maxLength").asInt()).isEqualTo(150);
        assertThat(awardNomination.at("/awardYear/minimum").asInt()).isEqualTo(1900);
        assertThat(awardNomination.at("/awardYear/maximum").asInt()).isEqualTo(2100);

        JsonNode userScore = schema.at(
                "/properties/users/items/properties/ratings/items/properties/score");
        assertThat(userScore.at("/minimum").decimalValue()).isEqualByComparingTo("1.0");
        assertThat(userScore.at("/maximum").decimalValue()).isEqualByComparingTo("10.0");
    }

    @Test
    void listsAreArraysOfObjects() {
        assertLists(new ObjectMapper().valueToTree(OpenRouter.movieDocumentsSchema()));
    }

    @Test
    void completionRequestUsesStrictJsonSchema() {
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
        assertThat(json.at("/response_format/json_schema/schema/type").asText())
                .isEqualTo("object");
    }

    private static void assertFields(JsonNode schema, Class<?> type) {
        var names = new ArrayList<String>();
        for (RecordComponent component : type.getRecordComponents()) {
            names.add(component.getName());
        }
        var actual = new ArrayList<String>();
        schema.get("properties").fieldNames().forEachRemaining(actual::add);
        assertThat(actual).containsExactlyInAnyOrderElementsOf(names);
        assertThat(schema.get("required")).isNull();
    }

    private static void assertObjects(JsonNode node) {
        if (node.isArray()) {
            node.forEach(OpenRouterSchemaTest::assertObjects);
            return;
        }
        if (!node.isObject()) {
            return;
        }
        if ("object".equals(node.path("type").asText())) {
            assertThat(node.get("additionalProperties").asBoolean()).isFalse();
            assertThat(node.get("required")).isNull();
        }
        node.forEach(OpenRouterSchemaTest::assertObjects);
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
        }
        node.forEach(OpenRouterSchemaTest::assertLists);
    }
}
