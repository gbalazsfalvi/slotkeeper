package io.github.gbalazsfalvi.slotkeeper.http;

import io.github.gbalazsfalvi.slotkeeper.permit.*;
import io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;

/** Owns a separately packaged issuer JVM, private identity files and a bounded readiness check. */
final class TestIssuer implements AutoCloseable {
  final Path material;
  final String password = "synthetic-http-fixture-store";
  final String jdbc;
  final int port;
  final String keyId;
  Process process;

  private TestIssuer(Path material, String jdbc, int port, String keyId) {
    this.material = material;
    this.jdbc = jdbc;
    this.port = port;
    this.keyId = keyId;
  }

  static TestIssuer start(Path material, String jdbc) throws Exception {
    return start(material, jdbc, "local-ml65-v1");
  }

  static TestIssuer start(Path material, String jdbc, String keyId) throws Exception {
    LocalMaterial.initialize(material, "synthetic-http-fixture-store".toCharArray());
    int port;
    try (var socket = new java.net.ServerSocket(0, 1, java.net.InetAddress.getLoopbackAddress())) {
      port = socket.getLocalPort();
    }
    var issuer = new TestIssuer(material, jdbc, port, keyId);
    issuer.restart();
    return issuer;
  }

  void restart() throws Exception {
    var pins = LocalMaterial.pins(material, password.toCharArray());
    var builder =
        new ProcessBuilder(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-Xmx256m",
            "-jar",
            System.getProperty("slotkeeper.test.issuerJar"),
            "--slotkeeper.admission.key-id=" + keyId);
    builder.redirectErrorStream(true).redirectOutput(logPath().toFile());
    var env = builder.environment();
    env.put("PORT", Integer.toString(port));
    env.put("SERVER_ADDRESS", "127.0.0.1");
    env.put("SLOTKEEPER_DB_URL", jdbc);
    env.put("SLOTKEEPER_ISSUER_PASSWORD", "local-http-issuer-only");
    env.put("SLOTKEEPER_TLS_PASSWORD", password);
    env.put("SLOTKEEPER_TLS_IDENTITY", material.resolve("issuer/identity.p12").toString());
    env.put("SLOTKEEPER_TLS_TRUST", material.resolve("issuer/trust.p12").toString());
    env.put("SLOTKEEPER_SIGNING_KEY", material.resolve("issuer/signing.key").toString());
    env.put("SLOTKEEPER_RECEIVER_PINS", pins.get("receiver1") + "," + pins.get("receiver2"));
    env.put("SLOTKEEPER_HEALTH_PIN", pins.get("health"));
    env.put("SLOTKEEPER_ADMISSION_WORKSPACES", DemoSeed.id("harbor") + "," + DemoSeed.id("studio"));
    process = builder.start();
    try (var client =
        HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(1))
            .sslContext(
                PinnedTls.context(
                    material.resolve("health/identity.p12"),
                    material.resolve("health/trust.p12"),
                    password.toCharArray()))
            .build()) {
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(40);
      while (true) {
        if (!process.isAlive())
          throw new IllegalStateException(
              "The packaged fixture issuer failed; inspect its private fixture log.");
        try {
          if (client
                  .send(
                      HttpRequest.newBuilder(URI.create("https://localhost:" + port + "/health"))
                          .timeout(Duration.ofSeconds(1))
                          .GET()
                          .build(),
                      HttpResponse.BodyHandlers.discarding())
                  .statusCode()
              == 200) break;
        } catch (java.io.IOException unavailable) {
          /* Bounded startup polling, no inferred readiness. */
        }
        if (System.nanoTime() > deadline)
          throw new IllegalStateException("Packaged fixture issuer readiness timed out.");
        Thread.sleep(50);
      }
    }
  }

  String[] receiverArguments(String identity) {
    return new String[] {
      "--slotkeeper.admission.endpoint=https://localhost:" + port + "/v1/hold-permits",
      "--slotkeeper.admission.key-id=" + keyId,
      "--slotkeeper.admission.public-key=" + material.resolve(identity + "/signing.pub"),
      "--slotkeeper.admission.tls-identity=" + material.resolve(identity + "/identity.p12"),
      "--slotkeeper.admission.tls-trust=" + material.resolve(identity + "/trust.p12"),
      "--slotkeeper.admission.tls-password=" + password,
      "--slotkeeper.admission.workspaces=" + DemoSeed.id("harbor") + "," + DemoSeed.id("studio")
    };
  }

  private Path logPath() {
    return material.resolve("process-private.log");
  }

  /** Only the JUnit temporary fixture calls this. Rehearsals retain their diagnostic logs. */
  void removeTemporaryLog() throws java.io.IOException, InterruptedException {
    if (process != null && process.isAlive())
      throw new IllegalStateException("Issuer still running");
    // Windows may briefly retain a handle after the child exits. Keep persistent errors visible.
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
    while (true) {
      try {
        Files.deleteIfExists(logPath());
        return;
      } catch (FileSystemException busy) {
        if (System.nanoTime() >= deadline) throw busy;
        Thread.sleep(50);
      }
    }
  }

  @Override
  public void close() {
    if (process == null || !process.isAlive()) return;
    process.destroy();
    try {
      if (!process.waitFor(5, TimeUnit.SECONDS)) {
        process.destroyForcibly();
        if (!process.waitFor(5, TimeUnit.SECONDS))
          throw new IllegalStateException("Test issuer did not stop");
      }
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      process.destroyForcibly();
    }
  }
}
