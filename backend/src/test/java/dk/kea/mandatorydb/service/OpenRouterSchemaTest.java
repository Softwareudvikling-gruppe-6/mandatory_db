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

/** Tests that the schema stays up to date with the document records. */
class OpenRouterSchemaTest {
    @Test
    void schemaMatchesTheDocumentRecords() throws Exception {
        JsonNode schema = new ObjectMapper().valueToTree(DataGenerateService.movieDocumentsSchema());
        assertFields(schema.at("/properties/movies/items"), MovieDocument.class);
        assertFields(schema.at("/properties/users/items"), UserDocument.class);
        assertFields(schema.at("/properties/people/items"), PersonDocument.class);
        assertFields(schema.at("/properties/awards"), AwardDocument.class);
        assertFields(new ObjectMapper().valueToTree(DataGenerateService.peopleSchema())
                .at("/properties/people/items"), PersonDocument.class);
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
        assertThat(schema.at("/properties/movies/items/properties/crew/items/properties/person/properties/firstName/type")
                .get(0).asText()).isEqualTo("string");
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
}
