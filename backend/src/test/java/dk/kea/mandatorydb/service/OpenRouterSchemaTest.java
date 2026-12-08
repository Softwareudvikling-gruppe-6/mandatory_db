package dk.kea.mandatorydb.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import dk.kea.mandatorydb.mongodb.model.PersonDocument;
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
}
