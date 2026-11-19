package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.*;
import java.io.IOException;
import java.net.*;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

/** A historical synchronous handler must not be assumed finished after a canceled exchange. */
@Timeout(8)
class ResponseAcknowledgementsTest {
  @Test
  void aCanceledExchangePoisonsHistoricalResponseAcknowledgement() throws Exception {
    var entered = new CountDownLatch(1);
    var release = new CountDownLatch(1);
    var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 4);
    try (var pool = Executors.newCachedThreadPool();
        var http = HttpClient.newHttpClient()) {
      server.setExecutor(pool);
      server.createContext(
          "/api/csrf",
          request ->
              respond(request, "{\"headerName\":\"X-CSRF-TOKEN\",\"token\":\"synthetic-only\"}"));
      server.createContext("/api/session", request -> respond(request, "{\"authenticated\":true}"));
      server.createContext(
          "/api/workspaces/",
          request -> {
            entered.countDown();
            try {
              release.await();
              respond(request, "{\"id\":\"" + UUID.randomUUID() + "\"}");
            } catch (InterruptedException interrupted) {
              Thread.currentThread().interrupt();
            } catch (IOException canceled) {
              /* The test deliberately cancels this connection. */
            } finally {
              request.close();
            }
          });
      server.start();
      var actor = new BrowserActor(http, server.getAddress().getPort(), "synthetic-session");
      var intent =
          new WorkloadIntent(
              0, UUID.randomUUID(), UUID.randomUUID(), Instant.now(), "timeout-proof");
      var client = pool.submit(() -> actor.hold(intent, System.nanoTime(), 250, new Random(3)));
      assertTrue(entered.await(2, TimeUnit.SECONDS));
      assertEquals(0, client.get(2, TimeUnit.SECONDS).status());
      assertTrue(actor.hasUnacknowledgedExchange());
      assertThrows(
          UnresolvedServerWork.class, () -> ResponseAcknowledgements.require(List.of(actor)));
      release.countDown();
      ResponseAcknowledgements.require(List.of());
    } finally {
      release.countDown();
      server.stop(0);
    }
  }

  private static void respond(HttpExchange exchange, String json) throws IOException {
    byte[] body = json.getBytes(StandardCharsets.UTF_8);
    exchange.sendResponseHeaders(200, body.length);
    try (var output = exchange.getResponseBody()) {
      output.write(body);
    }
  }
}
