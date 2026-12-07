package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class OpenRouter {
    public String movieDocuments() throws Exception {
        var mapper = new ObjectMapper();
        var body = mapper.createObjectNode().put("model", "openai/gpt-4o-mini");
        body.putArray("messages").addObject().put("role", "user").put("content", "Several real films, viewers, and people. Reuse the same ids and titles wherever they refer to each other. Some people have a nomination and some do not.");
        body.putObject("response_format").put("type", "json_schema").putObject("json_schema")
                .put("name", "movie_documents").put("strict", true)
                .set("schema", mapper.readTree(getClass().getResourceAsStream("/mongo-documents.schema.json")));
        return complete(mapper, body);
    }

    public List<Biography> biographies(List<PersonRef> people) throws Exception {
        var mapper = new ObjectMapper();
        JsonNode schema = mapper.readTree(getClass().getResourceAsStream("/biographies.schema.json"));
        String content = complete(mapper, mapper.valueToTree(biographyRequest(people, schema)));
        return mapper.readValue(content, Biographies.class).people();
    }

    static ChatRequest biographyRequest(List<PersonRef> people, JsonNode schema) throws Exception {
        return new ChatRequest(
                "openai/gpt-4o-mini",
                List.of(
                        new Message("system", "Write a short biography for each person. Keep each _id."),
                        new Message("user", new ObjectMapper().writeValueAsString(people))),
                new ResponseFormat("json_schema", new JsonSchema("biographies", true, schema)));
    }

    private String complete(ObjectMapper mapper, JsonNode body) throws Exception {
        var response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(
                URI.create("https://openrouter.ai/api/v1/chat/completions"))
                .header("Authorization", "Bearer " + System.getenv("OPENROUTER_API_KEY"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body))).build(),
                HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IllegalStateException(response.body());
        return mapper.readTree(response.body()).at("/choices/0/message/content").asText();
    }
}

record PersonRef(
        @JsonProperty("_id") int id,
        @JsonProperty("first_name") String firstName,
        @JsonProperty("last_name") String lastName) {
}

record Biography(@JsonProperty("_id") int id, String biography) {
}

record Biographies(List<Biography> people) {
}

record ChatRequest(
        String model,
        List<Message> messages,
        @JsonProperty("response_format") ResponseFormat responseFormat) {
}

record Message(String role, String content) {
}

record ResponseFormat(String type, @JsonProperty("json_schema") JsonSchema jsonSchema) {
}

record JsonSchema(String name, boolean strict, JsonNode schema) {
}
