package io.github.gbalazsfalvi.slotkeeper.admission;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.*;
import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** A fast first byte must not evade the complete-body issuer deadline or body allocation bound. */
class IssuerClientTest {
  @Test
  void aSaturatedTransportExecutorProducesABounded503() {
    var rejected = org.mockito.Mockito.mock(HttpClient.class);
    org.mockito.Mockito.when(
            rejected.sendAsync(
                org.mockito.ArgumentMatchers.any(HttpRequest.class),
                org.mockito.ArgumentMatchers.<HttpResponse.BodyHandler<byte[]>>any()))
        .thenThrow(new RejectedExecutionException("synthetic transport saturation"));
    var client = new IssuerClient(rejected, URI.create("https://localhost/v1/hold-permits"));
    assertEquals(
        ProblemCode.SERVICE_UNAVAILABLE,
        assertThrows(RuleViolation.class, () -> client.issue(INTENT)).code());
  }

  @TempDir static Path files;
  static HttpsServer server;
  static ExecutorService executor;
  static HttpClient transport;
  static final char[] PASSWORD = "synthetic-local-store-pass".toCharArray();
  static final HoldIntent INTENT =
      HoldIntent.of(
          new Actor(UUID.randomUUID()),
          UUID.randomUUID(),
          UUID.randomUUID(),
          Instant.parse("2026-11-20T10:00:00Z"),
          "bounded-http-request");

  @BeforeAll
  static void start() throws Exception {
    LocalMaterial.initialize(files, PASSWORD);
    server = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 4);
    var tls =
        PinnedTls.context(
            files.resolve("issuer/identity.p12"), files.resolve("issuer/trust.p12"), PASSWORD);
    server.setHttpsConfigurator(
        new HttpsConfigurator(tls) {
          @Override
          public void configure(HttpsParameters parameters) {
            var ssl = getSSLContext().getDefaultSSLParameters();
            ssl.setNeedClientAuth(true);
            parameters.setSSLParameters(ssl);
          }
        });
    executor = Executors.newVirtualThreadPerTaskExecutor();
    server.setExecutor(executor);
    server.createContext(
        "/slow",
        exchange -> {
          exchange.getRequestBody().readAllBytes();
          exchange.getResponseHeaders().set("Content-Type", "application/jose");
          exchange.sendResponseHeaders(200, 20);
          try (var body = exchange.getResponseBody()) {
            body.write('a');
            body.flush();
            try {
              Thread.sleep(3200);
            } catch (InterruptedException interrupted) {
              Thread.currentThread().interrupt();
            }
            body.write(new byte[19]);
          } catch (java.io.IOException closed) {
            /* Caller cancelled its bounded operation. */
          }
        });
    server.createContext(
        "/large",
        exchange -> {
          exchange.getRequestBody().readAllBytes();
          exchange.getResponseHeaders().set("Content-Type", "application/jose");
          exchange.sendResponseHeaders(200, 8193);
          try (var body = exchange.getResponseBody()) {
            body.write(new byte[8193]);
          }
        });
    server.createContext(
        "/limited",
        exchange -> {
          exchange.getRequestBody().readAllBytes();
          exchange.getResponseHeaders().set("Retry-After", "99999999");
          exchange.sendResponseHeaders(429, -1);
          exchange.close();
        });
    server.start();
    transport =
        HttpClient.newBuilder()
            .sslContext(
                PinnedTls.context(
                    files.resolve("receiver1/identity.p12"),
                    files.resolve("receiver1/trust.p12"),
                    PASSWORD))
            .build();
  }

  @AfterAll
  static void stop() {
    if (transport != null) transport.close();
    if (server != null) server.stop(0);
    if (executor != null) executor.close();
  }

  IssuerClient client(String path) {
    return new IssuerClient(
        transport, URI.create("https://localhost:" + server.getAddress().getPort() + path));
  }

  @Test
  void fullBodyHasOneTwoSecondDeadline() {
    long begin = System.nanoTime();
    assertEquals(
        ProblemCode.SERVICE_UNAVAILABLE,
        assertThrows(RuleViolation.class, () -> client("/slow").issue(INTENT)).code());
    assertTrue(Duration.ofNanos(System.nanoTime() - begin).toMillis() < 2900);
  }

  @Test
  void encodedAuthorityCannotExceedEightKibibytes() {
    assertEquals(
        ProblemCode.SERVICE_UNAVAILABLE,
        assertThrows(RuleViolation.class, () -> client("/large").issue(INTENT)).code());
  }

  @Test
  void policyRetryHintsAreBounded() {
    assertEquals(
        600,
        assertThrows(AdmissionBackoff.class, () -> client("/limited").issue(INTENT)).retryAfter());
  }
}
