package io.github.gbalazsfalvi.slotkeeper.intelligence;

import java.io.IOException;
import java.net.*;
import java.net.http.*;
import java.time.Duration;
import tools.jackson.databind.*;
import tools.jackson.databind.json.JsonMapper;

/** Internal bounded service calls. Endpoints are fixed by the local Compose network. */
final class Remote {
  private final HttpClient client =
      HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(1)).build();
  final JsonMapper json;

  Remote(JsonMapper json) {
    this.json = json;
  }

  JsonNode call(String method, String url, Object payload) {
    try {
      var body =
          payload == null
              ? HttpRequest.BodyPublishers.noBody()
              : HttpRequest.BodyPublishers.ofString(
                  payload instanceof String raw ? raw : json.writeValueAsString(payload));
      var request =
          HttpRequest.newBuilder(URI.create(url))
              .timeout(Duration.ofSeconds(4))
              .header("Content-Type", "application/json")
              .method(method, body)
              .build();
      var reply = client.send(request, HttpResponse.BodyHandlers.ofString());
      if (reply.statusCode() == 404 && method.equals("HEAD")) return null;
      if (reply.statusCode() / 100 != 2)
        throw new IllegalStateException("Internal service status " + reply.statusCode());
      return reply.body().isEmpty() ? json.createObjectNode() : json.readTree(reply.body());
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Shutdown");
    } catch (IOException failure) {
      throw new IllegalStateException("Internal service unavailable");
    }
  }
}
