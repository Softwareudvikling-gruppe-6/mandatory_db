package dk.kea.mandatorydb.service;

import com.fasterxml.jackson.databind.*;
import java.net.URI;
import java.net.http.*;
import org.springframework.stereotype.Component;

@Component
public class OpenRouter {
    public String movieDocuments() throws Exception {
        var mapper = new ObjectMapper();
        var body = mapper.createObjectNode().put("model", "openai/gpt-4o-mini");
        body.putArray("messages").addObject().put("role", "user").put("content", "One real film with its actual release date, its real director, a specific viewer with a personal username and email, and the specific prize that film was nominated for. Reuse the same ids and the film title in the watchlist, nomination, and credit.");
        body.putObject("response_format").put("type", "json_schema").putObject("json_schema")
                .put("name", "movie_documents").put("strict", true)
                .set("schema", mapper.readTree(getClass().getResourceAsStream("/mongo-documents.schema.json")));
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
