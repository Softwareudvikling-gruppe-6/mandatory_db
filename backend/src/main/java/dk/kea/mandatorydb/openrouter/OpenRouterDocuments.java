package dk.kea.mandatorydb.openrouter;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

public final class OpenRouterDocuments {
  private static final ObjectMapper JSON = new ObjectMapper();
  private static final String SCHEMA = load();

  private OpenRouterDocuments() {}

  public static String complete(String baseUrl, String apiKey, String model, String prompt)
      throws IOException, InterruptedException {
    ObjectNode body = JSON.createObjectNode();
    body.put("model", model);
    body.putArray("messages").addObject().put("role", "user").put("content", prompt);
    ObjectNode format = body.putObject("response_format");
    format.put("type", "json_schema");
    ObjectNode schema = format.putObject("json_schema");
    schema.put("name", "mongodb_documents");
    schema.put("strict", true);
    schema.set("schema", JSON.readTree(SCHEMA));
    body.putObject("provider").put("require_parameters", true);
    HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/api/v1/chat/completions"))
        .timeout(Duration.ofSeconds(180))
        .header("Authorization", "Bearer " + apiKey)
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(body)))
        .build();
    HttpResponse<String> response = HttpClient.newHttpClient()
        .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    if (response.statusCode() != 200) {
      throw new IllegalStateException(
          "OpenRouter " + response.statusCode() + ": " + response.body());
    }
    String content = JSON.readTree(response.body())
        .path("choices").path(0).path("message").path("content").asText(null);
    if (content == null) {
      throw new IllegalStateException(response.body());
    }
    return content;
  }

  private static String load() {
    try (InputStream in = OpenRouterDocuments.class.getResourceAsStream(
        "/mongo-documents.schema.json")) {
      if (in == null) {
        throw new IllegalStateException("missing mongo-documents.schema.json");
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8).trim();
    } catch (IOException ex) {
      throw new IllegalStateException(ex);
    }
  }
}
