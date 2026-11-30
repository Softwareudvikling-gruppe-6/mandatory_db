package dk.kea.mandatorydb.openrouter;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class OpenRouterDocumentsTest {

  @Test
  void sendsMongoSchemaAndReturnsDocument() throws Exception {
    AtomicReference<String> body = new AtomicReference<>();
    HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/api/v1/chat/completions", exchange -> {
      body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
      byte[] response = ("{\"choices\":[{\"message\":{\"content\":"
          + "\"{\\\"movies\\\":{\\\"title\\\":\\\"Die Hard\\\"}}\"}}]}")
          .getBytes(StandardCharsets.UTF_8);
      exchange.sendResponseHeaders(200, response.length);
      exchange.getResponseBody().write(response);
      exchange.close();
    });
    server.start();
    try {
      String url = "http://127.0.0.1:" + server.getAddress().getPort();
      String json = OpenRouterDocuments.complete(url, "k", "m", "Die Hard");
      assertThat(body.get()).contains("\"json_schema\"", "watchlists", "nominations", "credits");
      assertThat(json).contains("Die Hard");
    } finally {
      server.stop(0);
    }
  }
}
