package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

public class OpenRouter {
    private static final URI CHAT = URI.create("https://openrouter.ai/api/v1/chat/completions");
    private static final String MODEL = "openai/gpt-4o-mini";

    private final ObjectMapper mapper = new ObjectMapper();
    private final String schema = readSchema();

    public JsonNode movieDocuments(String apiKey, String prompt) throws IOException, InterruptedException {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", MODEL);
        body.putArray("messages").addObject().put("role", "user").put("content", prompt);

        ObjectNode jsonSchema = body.putObject("response_format")
                .put("type", "json_schema")
                .putObject("json_schema");
        jsonSchema.put("name", "movie_documents");
        jsonSchema.put("strict", true);
        jsonSchema.set("schema", mapper.readTree(schema));

        HttpRequest request = HttpRequest.newBuilder(CHAT)
                .header("Authorization", "Bearer " + apiKey)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                .build();

        HttpResponse<String> response = HttpClient.newHttpClient()
                .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200) {
            throw new IllegalStateException(response.statusCode() + ": " + response.body());
        }

        String text = mapper.readTree(response.body())
                .path("choices").path(0).path("message").path("content").asText(null);
        if (text == null) {
            throw new IllegalStateException(response.body());
        }
        return mapper.readTree(text);
    }

    private static String readSchema() {
        try (InputStream in = OpenRouter.class.getResourceAsStream("/mongo-documents.schema.json")) {
            if (in == null) {
                throw new IllegalStateException("missing mongo-documents.schema.json");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
