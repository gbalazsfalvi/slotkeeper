package io.github.gbalazsfalvi.slotkeeper.http;

import com.zaxxer.hikari.HikariDataSource;
import io.github.gbalazsfalvi.slotkeeper.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import io.github.gbalazsfalvi.slotkeeper.persistence.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

/** Test-only receiver process; it owns no issuer signing key and never prints an envelope. */
public final class PqcReceiverWorker {
  private static final JsonMapper JSON =
      JsonMapper.builder(
              JsonFactory.builder().enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION).build())
          .enable(
              DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES,
              DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .build();
  private static final UUID WORKSPACE = DemoSeed.id("harbor"), ROOM = DemoSeed.id("harbor-oak");

  private PqcReceiverWorker() {}

  /**
   * Runs only an explicitly selected private test fixture, absent from normal runtime artifacts.
   *
   * @param args contention worker/directory or fixed-trust public-key/key-id configuration
   */
  public static void main(String[] args) {
    try {
      if (args.length != 3) throw new IllegalArgumentException("Invalid fixture arguments.");
      if (args[0].equals("contention")) contention(Integer.parseInt(args[1]), Path.of(args[2]));
      else if (args[0].equals("trust")) trust(Path.of(args[1]), args[2]);
      else throw new IllegalArgumentException("Unknown fixture role.");
    } catch (Exception failed) {
      // Exception messages can contain parser input. Only a bounded type is retained privately.
      String type = failed.getClass().getSimpleName();
      System.err.println(
          "Owned receiver fixture failed: "
              + (type.matches("[A-Za-z0-9]{1,64}") ? type : "ExecutionFailure"));
      System.exit(2);
    }
  }

  private static void contention(int worker, Path directory) throws Exception {
    if (worker < 0 || worker > 1)
      throw new IllegalArgumentException("Two configured fixture receivers are required.");
    var env = System.getenv();
    Path material = Path.of(env.get("SK_PQC_MATERIAL"));
    var primitive = new MlDsa65Signatures();
    String keyId = env.get("SK_PQC_KEY_ID");
    var key =
        primitive.readPublicKey(
            Files.readAllBytes(material.resolve("receiver" + (worker + 1) + "/signing.pub")));
    var codec =
        new PermitCodec(primitive, "urn:slotkeeper:issuer:local", "urn:slotkeeper:booking:local");
    Instant start = Instant.parse(env.get("SK_PQC_SLOT"));
    boolean replay = "replay".equals(env.get("SK_PQC_WORKLOAD"));
    int actorsPerWorker = replay ? 1 : 50;
    try (var source = new HikariDataSource();
        var client =
            HttpClient.newBuilder()
                .sslContext(
                    PinnedTls.context(
                        material.resolve("receiver" + (worker + 1) + "/identity.p12"),
                        material.resolve("receiver" + (worker + 1) + "/trust.p12"),
                        env.get("SK_PQC_STORE_PASSWORD").toCharArray()))
                .connectTimeout(Duration.ofSeconds(1))
                .version(HttpClient.Version.HTTP_1_1)
                .build()) {
      source.setJdbcUrl(
          env.get("SK_PQC_DB_URL")
              + "&ApplicationName=slotkeeper-pqc-worker-"
              + worker
              + "&connectTimeout=2&socketTimeout=10");
      source.setUsername("slotkeeper_app");
      source.setPassword(env.get("SK_PQC_DB_PASSWORD"));
      source.setMaximumPoolSize(8);
      source.setMinimumIdle(1);
      source.setConnectionTimeout(3000);
      var unit = new JdbcBookingUnitOfWork(source);
      var reservations = new ReservationService(unit, BookingPolicy.defaults());
      var gateway =
          new IssuerClient(
              client,
              URI.create(
                  "https://localhost:"
                      + Integer.parseInt(env.get("SK_PQC_ISSUER_PORT"))
                      + "/v1/hold-permits"));
      var admission =
          new PermitAdmission(
              gateway,
              codec,
              Map.of(keyId, key),
              new WorkspaceCapacity(Set.of(WORKSPACE, DemoSeed.id("studio"))));
      // No business effect is written while warming SQL mappings and the real service TLS link.
      reservations.findHoldReplay(
          new Actor(DemoSeed.id("pqc-contender-" + (replay ? 0 : worker * 50))),
          WORKSPACE,
          ROOM,
          start,
          "contention-warm-read");
      unit.execute(
          tx -> {
            tx.lockSlot(WORKSPACE, ROOM, start);
            tx.now();
            return Boolean.TRUE;
          });
      var health =
          client.send(
              HttpRequest.newBuilder(
                      URI.create(
                          "https://localhost:"
                              + Integer.parseInt(env.get("SK_PQC_ISSUER_PORT"))
                              + "/health"))
                  .timeout(Duration.ofSeconds(5))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.discarding());
      if (health.statusCode() != 200)
        throw new IllegalStateException("Pinned issuer health failed.");
      write(
          directory.resolve("warm-" + worker + ".json"),
          Map.of("pid", ProcessHandle.current().pid()));
      await(directory.resolve("issue"), 40);
      List<HoldPermit> permits = new ArrayList<>();
      int early = 0;
      long admissionDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(25);
      for (int offset = 0; offset < actorsPerWorker; offset++) {
        int index = replay ? 0 : worker * 50 + offset;
        Actor actor = new Actor(DemoSeed.id("pqc-contender-" + index));
        var intent = HoldIntent.of(actor, WORKSPACE, ROOM, start, "pqc-contender-" + index);
        while (true) {
          try {
            permits.add(admission.admit(intent));
            break;
          } catch (RuleViolation unavailable) {
            if (!Set.of(ProblemCode.RESOURCE_BUSY, ProblemCode.SERVICE_UNAVAILABLE)
                    .contains(unavailable.code())
                || System.nanoTime() > admissionDeadline) throw unavailable;
            early++;
            Thread.sleep(5L + (index % 7));
          }
        }
      }
      write(
          directory.resolve("admitted-" + worker + ".json"),
          Map.of(
              "pid",
              ProcessHandle.current().pid(),
              "verified",
              permits.size(),
              "minimumExpiry",
              permits.stream().mapToLong(HoldPermit::expiresAt).min().orElseThrow(),
              "earlyRejections",
              early));
      await(directory.resolve("start"), 15);
      var outcomes = new TreeMap<String, Integer>();
      try (var pool = Executors.newFixedThreadPool(8)) {
        var jobs = new ArrayList<Future<String>>();
        for (int offset = 0; offset < actorsPerWorker; offset++) {
          int index = replay ? 0 : worker * 50 + offset;
          HoldPermit permit = permits.get(offset);
          jobs.add(
              pool.submit(
                  () -> {
                    try {
                      var view =
                          reservations.createHold(
                              new Actor(DemoSeed.id("pqc-contender-" + index)),
                              WORKSPACE,
                              ROOM,
                              start,
                              "pqc-contender-" + index,
                              permit);
                      return view.replayed() ? "REPLAYED" : "CREATED";
                    } catch (RuleViolation rule) {
                      return rule.code().name();
                    } catch (org.springframework.dao.DataAccessException unavailable) {
                      for (Throwable cause = unavailable; cause != null; cause = cause.getCause()) {
                        if (cause instanceof java.sql.SQLException sql
                            && sql.getSQLState() != null
                            && sql.getSQLState().matches("[A-Z0-9]{5}"))
                          return "DATABASE_" + sql.getSQLState();
                      }
                      return "DATABASE_ERROR";
                    }
                  }));
        }
        for (var job : jobs) outcomes.merge(job.get(45, TimeUnit.SECONDS), 1, Integer::sum);
      }
      write(directory.resolve("result-" + worker + ".json"), Map.of("outcomes", outcomes));
    }
  }

  private static void trust(Path publicFile, String keyId) throws Exception {
    var primitive = new MlDsa65Signatures();
    var key = primitive.readPublicKey(Files.readAllBytes(publicFile));
    var codec =
        new PermitCodec(primitive, "urn:slotkeeper:issuer:local", "urn:slotkeeper:booking:local");
    try (var input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8))) {
      System.out.println("READY");
      System.out.flush();
      while (true) {
        String line = boundedLine(input, 12288);
        if (line == null) return;
        try {
          var command = JSON.readValue(line, VerificationCommand.class);
          codec.verify(command.envelope(), command.expected(), Map.of(keyId, key));
          System.out.println("ACCEPT");
        } catch (RuntimeException invalid) {
          System.out.println("REJECT");
        }
        System.out.flush();
      }
    }
  }

  private record VerificationCommand(String envelope, HoldIntent expected) {}

  private static String boundedLine(Reader reader, int limit) throws IOException {
    var line = new StringBuilder();
    int ch;
    while ((ch = reader.read()) != -1) {
      if (ch == '\n') return line.toString();
      if (line.length() >= limit) throw new IOException("Private control frame exceeds its bound.");
      line.append((char) ch);
    }
    return line.isEmpty() ? null : line.toString();
  }

  private static void await(Path file, int seconds) throws Exception {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    while (!Files.isRegularFile(file)) {
      if (System.nanoTime() > deadline)
        throw new IllegalStateException("Private fixture barrier timed out.");
      Thread.sleep(10);
    }
  }

  private static void write(Path file, Object value) throws IOException {
    Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
    Files.writeString(temporary, JSON.writeValueAsString(value));
    Files.move(temporary, file, StandardCopyOption.ATOMIC_MOVE);
  }
}
