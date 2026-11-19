package io.github.gbalazsfalvi.slotkeeper.issuer;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;

/** Actual JSSE/Tomcat mTLS, exact leaf pins, closed service schema and verifiable issuance. */
class IssuerHttpsTest {
  @TempDir static Path material;
  static ConfigurableApplicationContext server;
  static URI endpoint;
  static final char[] PASSWORD = "synthetic-local-store-pass".toCharArray();

  @BeforeAll
  static void start() throws Exception {
    JdbcGrantLedgerTest.database();
    LocalMaterial.initialize(material, PASSWORD);
    var pins = LocalMaterial.pins(material, PASSWORD);
    var intentWorkspace = UUID.fromString("00000000-0000-4000-8000-000000000002");
    server =
        new SpringApplicationBuilder(IssuerApplication.class)
            .run(
                "--spring.config.name=issuer",
                "--server.port=0",
                "--server.address=127.0.0.1",
                "--server.ssl.key-store=" + material.resolve("issuer/identity.p12").toUri(),
                "--server.ssl.trust-store=" + material.resolve("issuer/trust.p12").toUri(),
                "--server.ssl.key-store-password=" + new String(PASSWORD),
                "--server.ssl.trust-store-password=" + new String(PASSWORD),
                "--spring.datasource.url=" + JdbcGrantLedgerTest.issuer.getUrl(),
                "--spring.datasource.password=fixture-only",
                "--slotkeeper.admission.private-key=" + material.resolve("issuer/signing.key"),
                "--slotkeeper.admission.receiver-pins="
                    + pins.get("receiver1")
                    + ","
                    + pins.get("receiver2"),
                "--slotkeeper.admission.health-pin=" + pins.get("health"),
                "--slotkeeper.admission.workspaces="
                    + intentWorkspace
                    + ",00000000-0000-4000-8000-000000000005");
    endpoint =
        URI.create(
            "https://localhost:"
                + ((WebServerApplicationContext) server).getWebServer().getPort()
                + "/v1/hold-permits");
  }

  @AfterAll
  static void stop() {
    if (server != null) server.close();
    JdbcGrantLedgerTest.stop();
  }

  static HttpClient client(String name) throws Exception {
    return HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(2))
        .sslContext(
            PinnedTls.context(
                material.resolve(name + "/identity.p12"),
                material.resolve(name + "/trust.p12"),
                PASSWORD))
        .build();
  }

  @Test
  void receiverReceivesVerifiableAuthorityAndHealthIdentityCannotIssue() throws Exception {
    var intent =
        io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent.of(
            new io.github.gbalazsfalvi.slotkeeper.core.identity.Actor(UUID.randomUUID()),
            UUID.fromString("00000000-0000-4000-8000-000000000002"),
            UUID.randomUUID(),
            java.time.Instant.parse("2026-11-20T10:00:00Z"),
            "actual-tls-request");
    String body =
        tools.jackson.databind.json.JsonMapper.builder()
            .build()
            .writeValueAsString(new GrantRequest(intent, true));
    var request =
        HttpRequest.newBuilder(endpoint)
            .timeout(Duration.ofSeconds(4))
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body))
            .build();
    try (var receiver = client("receiver1");
        var health = client("health")) {
      var response = receiver.send(request, HttpResponse.BodyHandlers.ofString());
      assertEquals(200, response.statusCode());
      var ml = new MlDsa65Signatures();
      var codec =
          new PermitCodec(ml, "urn:slotkeeper:issuer:local", "urn:slotkeeper:booking:local");
      assertEquals(
          intent,
          codec
              .verify(
                  response.body(),
                  intent,
                  Map.of(
                      "local-ml65-v1",
                      ml.readPublicKey(
                          Files.readAllBytes(material.resolve("receiver1/signing.pub")))))
              .intent());
      assertEquals(403, health.send(request, HttpResponse.BodyHandlers.discarding()).statusCode());
      var oversized =
          HttpRequest.newBuilder(endpoint)
              .header("Content-Type", "application/json")
              .POST(HttpRequest.BodyPublishers.ofString("x".repeat(2049)))
              .build();
      assertEquals(
          413, receiver.send(oversized, HttpResponse.BodyHandlers.discarding()).statusCode());
      var unknown =
          HttpRequest.newBuilder(endpoint)
              .header("Content-Type", "application/json")
              .POST(
                  HttpRequest.BodyPublishers.ofString(
                      body.substring(0, body.length() - 1) + ",\"audience\":\"wrong\"}"))
              .build();
      assertEquals(
          400, receiver.send(unknown, HttpResponse.BodyHandlers.discarding()).statusCode());
    }
  }

  @Test
  void missingClientIdentityAndWrongServerTrustCannotReachIssuance() throws Exception {
    var trust = java.security.KeyStore.getInstance("PKCS12");
    try (var input = Files.newInputStream(material.resolve("receiver1/trust.p12"))) {
      trust.load(input, PASSWORD);
    }
    var managers =
        javax.net.ssl.TrustManagerFactory.getInstance(
            javax.net.ssl.TrustManagerFactory.getDefaultAlgorithm());
    managers.init(trust);
    var context = javax.net.ssl.SSLContext.getInstance("TLSv1.3");
    context.init(
        new javax.net.ssl.KeyManager[0],
        managers.getTrustManagers(),
        new java.security.SecureRandom());
    try (var unauthenticated = HttpClient.newBuilder().sslContext(context).build()) {
      assertThrows(
          Exception.class,
          () ->
              unauthenticated.send(
                  HttpRequest.newBuilder(endpoint).GET().build(),
                  HttpResponse.BodyHandlers.discarding()));
    }
    try (var wrongTrust =
        HttpClient.newBuilder()
            .sslContext(
                PinnedTls.context(
                    material.resolve("receiver1/identity.p12"),
                    material.resolve("issuer/trust.p12"),
                    PASSWORD))
            .build()) {
      assertThrows(
          javax.net.ssl.SSLException.class,
          () ->
              wrongTrust.send(
                  HttpRequest.newBuilder(endpoint).GET().build(),
                  HttpResponse.BodyHandlers.discarding()));
    }
  }
}
