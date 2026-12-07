package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import java.util.List;
import java.util.Map;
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

    public String biographies(List<Map<String, Object>> people) throws Exception {
        var mapper = new ObjectMapper();
        JsonNode schema = mapper.readTree(getClass().getResourceAsStream("/biographies.schema.json"));
        return complete(mapper, mapper.valueToTree(biographyRequest(people, schema)));
    }

    static Map<String, Object> biographyRequest(List<Map<String, Object>> people, JsonNode schema) {
        return Map.of(
                "model", "openai/gpt-4o-mini",
                "messages", List.of(
                        Map.of("role", "system", "content", "Write a short biography for each person. Keep each _id."),
                        Map.of("role", "user", "content", people)),
                "response_format", Map.of(
                        "type", "json_schema",
                        "json_schema", Map.of(
                                "name", "biographies",
                                "strict", true,
                                "schema", schema)));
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
