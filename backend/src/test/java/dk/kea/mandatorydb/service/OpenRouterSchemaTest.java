package dk.kea.mandatorydb.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests that the schema stays up to date with the documents. */
class OpenRouterSchemaTest {
    @Test
    void peopleSchemaUsesTheFieldsOnTheDocuments() throws Exception {
        var alive = person(1, "Ridley", "Scott", null);
        var dead = person(2, "Stanley", "Kubrick", "1999-03-07");
        JsonNode items = new ObjectMapper()
                .valueToTree(OpenRouter.peopleSchema(List.of(alive, dead)))
                .at("/properties/people/items");

        assertThat(items.at("/properties/_id/type").asText()).isEqualTo("integer");
        assertThat(items.at("/properties/firstName/type").asText()).isEqualTo("string");
        assertThat(items.at("/properties/biography/type").asText()).isEqualTo("string");
        assertThat(items.at("/properties/deathDate/type").get(0).asText()).isEqualTo("string");
        assertThat(items.at("/properties/deathDate/type").get(1).asText()).isEqualTo("null");
        assertThat(items.at("/properties/note").isMissingNode()).isTrue();
        assertThat(items.get("required").toString()).doesNotContain("note");
    }

    private static Map<String, Object> person(int id, String first, String last, String deathDate) {
        var person = new LinkedHashMap<String, Object>();
        person.put("_id", id);
        person.put("firstName", first);
        person.put("lastName", last);
        person.put("birthDate", "1937-11-30");
        person.put("deathDate", deathDate);
        person.put("biography", "Fictional film industry professional.");
        person.put("note", null);
        return person;
    }
}
