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
import org.junit.jupiter.api.Test;
import org.springframework.data.annotation.Id;

/** Tests that the schema stays up to date with the documents. */
class OpenRouterSchemaTest {
    @Test
    void peopleSchemaMatchesPersonDocument() throws Exception {
        JsonNode items = new ObjectMapper()
                .valueToTree(OpenRouter.peopleSchema())
                .at("/properties/people/items");
        var names = new ArrayList<String>();
        for (RecordComponent component : PersonDocument.class.getRecordComponents()) {
            boolean id = component.getDeclaringRecord().getDeclaredField(component.getName())
                    .getAnnotation(Id.class) != null;
            String name = id ? "_id" : component.getName();
            names.add(name);
            JsonNode type = items.at("/properties/" + name + "/type");
            if (id) {
                assertThat(type.asText()).isEqualTo("integer");
            } else {
                assertThat(type.get(0).asText()).isEqualTo("string");
                assertThat(type.get(1).asText()).isEqualTo("null");
            }
        }
        assertThat(items.get("required")).extracting(JsonNode::asText).containsExactlyElementsOf(names);
        assertThat(items.get("properties").size()).isEqualTo(names.size());
    }

    @Test
    void movieDocumentsSchemaMatchesTheDocumentRecords() throws Exception {
        JsonNode schema = new ObjectMapper().valueToTree(OpenRouter.movieDocumentsSchema());
        assertFields(schema.at("/properties/movies/items"), MovieDocument.class);
        assertFields(schema.at("/properties/users/items"), UserDocument.class);
        assertFields(schema.at("/properties/people/items"), PersonDocument.class);
        assertFields(schema.at("/properties/awards"), AwardDocument.class);
        assertThat(schema.at("/properties/movies/items/properties/release_date").isMissingNode()).isTrue();
        assertThat(schema.at("/properties/movies/items/properties/crew/items/properties/person/properties/firstName/type")
                .get(0).asText()).isEqualTo("string");
        assertThat(schema.at("/properties/movies/items/properties/title/minLength").asInt()).isEqualTo(1);
        assertThat(schema.at("/properties/movies/items/properties/title/maxLength").asInt()).isEqualTo(200);
        assertThat(schema.at("/properties/movies/items/properties/runtimeMinutes/minimum").asInt()).isEqualTo(1);
        assertThat(schema.at("/properties/movies/items/properties/ratings/items/properties/score/minimum")
                .decimalValue()).isEqualByComparingTo("1.0");
        assertThat(schema.at("/properties/movies/items/properties/ratings/items/properties/score/maximum")
                .decimalValue()).isEqualByComparingTo("10.0");
        assertThat(schema.at("/properties/awards/properties/nominations/items/properties/awardYear/minimum").asInt())
                .isEqualTo(1900);
        assertThat(schema.at("/properties/awards/properties/nominations/items/properties/awardYear/maximum").asInt())
                .isEqualTo(2100);
    }

    private static void assertFields(JsonNode schema, Class<?> type) throws Exception {
        var names = new ArrayList<String>();
        for (RecordComponent component : type.getRecordComponents()) {
            boolean id = type.getDeclaredField(component.getName()).getAnnotation(Id.class) != null;
            names.add(id ? "_id" : component.getName());
        }
        assertThat(schema.get("required")).extracting(JsonNode::asText).containsExactlyElementsOf(names);
        assertThat(schema.get("properties").size()).isEqualTo(names.size());
    }
}
