package io.github.gbalazsfalvi.slotkeeper.http;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.HikariDataSource;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import io.github.gbalazsfalvi.slotkeeper.persistence.*;
import io.github.gbalazsfalvi.slotkeeper.support.FixtureOwners;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

/** Separate packaged issuer and receiver workers prove real admission before contended writes. */
@Tag("docker")
class PqcSecurityRehearsalTest {
  static final PostgreSQLContainer DB =
      new PostgreSQLContainer(
              DockerImageName.parse(
                      "postgres:18.7@sha256:2ea8630df176ad090ec92136dee850397c5af8781e4bcf2e4162593691c61bbc")
                  .asCompatibleSubstituteFor("postgres"))
          .withCreateContainerCmdModifier(
              command ->
                  command
                      .getHostConfig()
                      .withPortBindings(
                          new com.github.dockerjava.api.model.PortBinding(
                              com.github.dockerjava.api.model.Ports.Binding.bindIpAndPort(
                                  "127.0.0.1", 0),
                              new com.github.dockerjava.api.model.ExposedPort(5432))));
  static final JsonMapper JSON = JsonMapper.builder().build();
  static HikariDataSource owner;

  @TempDir(cleanup = CleanupMode.ON_SUCCESS)
  Path directory;

  JdbcTemplate sql;
  TestIssuer issuer;
  Instant slot;

  @BeforeAll
  static void database() {
    DB.start();
    owner =
        FixtureOwners.open(
            DB.getJdbcUrl() + "&currentSchema=slotkeeper", DB.getUsername(), DB.getPassword());
    var admin = new JdbcTemplate(owner);
    admin.execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD 'local-http-test-only'");
    admin.execute("CREATE ROLE slotkeeper_issuer LOGIN PASSWORD 'local-http-issuer-only'");
    Flyway.configure()
        .dataSource(owner)
        .schemas("slotkeeper")
        .defaultSchema("slotkeeper")
        .load()
        .migrate();
  }

  @AfterAll
  static void stop() {
    if (owner != null) owner.close();
    DB.stop();
  }

  @BeforeEach
  void fixture() throws Exception {
    sql = new JdbcTemplate(owner);
    sql.execute(
        "TRUNCATE booking_events,idempotency_records,admission_redemptions,admission_grants,admission_guards,actor_booking_guards,reservations,slots,rooms,workspace_memberships,users,workspaces,decision_clock CASCADE");
    sql.update("INSERT INTO decision_clock(id,last_observed) VALUES(1,clock_timestamp())");
    DemoSeed.populate(owner);
    slot =
        LocalDate.now(ZoneId.of("Europe/Budapest"))
            .plusDays(1)
            .atTime(10, 0)
            .atZone(ZoneId.of("Europe/Budapest"))
            .toInstant();
    issuer = TestIssuer.start(directory.resolve("material"), owner.getJdbcUrl());
  }

  @AfterEach
  void issuerStop() {
    if (issuer != null) issuer.close();
  }

  @Test
  void oneHundredVerifiedAdmissionsReachTwoConcurrentSqlWorkersBeforeOneEffect() throws Exception {
    runContention(false);
  }

  @Test
  void theSameGrantAcrossReceiverJvmsCreatesOneEffectAndOneAuthorizedReplay() throws Exception {
    runContention(true);
  }

  private void runContention(boolean replay) throws Exception {
    int expectedActors = replay ? 1 : 100, expectedAdmissions = replay ? 2 : 100;
    for (int i = 0; i < expectedActors; i++) {
      UUID id = DemoSeed.id("pqc-contender-" + i);
      sql.update(
          "INSERT INTO users(id,username,display_name,password_hash) SELECT ?,?,? ,password_hash FROM users WHERE username='alex'",
          id,
          "pqc-contender-" + i,
          "Synthetic contender " + i);
      sql.update(
          "INSERT INTO workspace_memberships(workspace_id,user_id,role) VALUES(?,?,'MEMBER')",
          DemoSeed.id("harbor"),
          id);
    }
    List<Process> workers = new ArrayList<>();
    try {
      for (int worker = 0; worker < 2; worker++)
        workers.add(
            PqcRehearsalProcess.startContention(
                worker, directory, issuer, slot, owner.getJdbcUrl(), replay));
      PqcRehearsalProcess.awaitFiles(directory, List.of("warm-0.json", "warm-1.json"), workers, 40);
      // Warm the actual issuer's signing path with a different synthetic subject, outside counts.
      PqcRehearsalProcess.warmIssuer(issuer, slot);
      Files.writeString(directory.resolve("issue"), "issue");
      PqcRehearsalProcess.awaitFiles(
          directory, List.of("admitted-0.json", "admitted-1.json"), workers, 28);
      int admitted = 0, early = 0;
      long minimumExpiry = Long.MAX_VALUE;
      for (int worker = 0; worker < 2; worker++) {
        var ready =
            JSON.readTree(Files.readString(directory.resolve("admitted-" + worker + ".json")));
        assertEquals(workers.get(worker).pid(), ready.get("pid").asLong());
        admitted += ready.get("verified").asInt();
        early += ready.get("earlyRejections").asInt();
        minimumExpiry = Math.min(minimumExpiry, ready.get("minimumExpiry").asLong());
      }
      assertEquals(expectedAdmissions, admitted);
      try (var observedClock = new DatabaseTime(owner)) {
        assertTrue(
            observedClock.now().isBefore(Instant.ofEpochSecond(minimumExpiry).minusSeconds(5)),
            "All admitted permits must have physical decision-time headroom before the barrier.");
      }
      int peak = 0, overlap = 0;
      try (var blocker = owner.getConnection()) {
        blocker.setAutoCommit(false);
        try (var lock =
            blocker.prepareStatement("SELECT id FROM slotkeeper.rooms WHERE id=? FOR UPDATE")) {
          lock.setObject(1, DemoSeed.id("harbor-oak"));
          try (var rows = lock.executeQuery()) {
            assertTrue(rows.next());
          }
        }
        Files.writeString(directory.resolve("start"), "start");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(4);
        while (overlap < 2) {
          var waits =
              sql.queryForList(
                  "SELECT application_name,count(*) AS waiting FROM pg_stat_activity WHERE application_name IN ('slotkeeper-pqc-worker-0','slotkeeper-pqc-worker-1') AND wait_event_type='Lock' GROUP BY application_name");
          peak =
              Math.max(
                  peak,
                  waits.stream().mapToInt(row -> ((Number) row.get("waiting")).intValue()).sum());
          overlap = Math.max(overlap, waits.size());
          assertTrue(
              System.nanoTime() < deadline,
              "Both admitted receiver JVMs must actually wait in SQL.");
          Thread.sleep(10);
        }
        blocker.commit();
      }
      for (Process worker : workers) {
        assertTrue(worker.waitFor(50, TimeUnit.SECONDS));
        assertEquals(
            0,
            worker.exitValue(),
            "Receiver worker failed; inspect retained private synthetic fixture.");
      }
      var outcomes = new TreeMap<String, Integer>();
      for (int worker = 0; worker < 2; worker++) {
        var result =
            JSON.readTree(Files.readString(directory.resolve("result-" + worker + ".json")));
        for (var entry : result.get("outcomes").properties())
          outcomes.merge(entry.getKey(), entry.getValue().asInt(), Integer::sum);
      }
      assertEquals(1, outcomes.getOrDefault("CREATED", 0));
      assertEquals(
          expectedAdmissions, outcomes.values().stream().mapToInt(Integer::intValue).sum());
      assertTrue(
          outcomes.keySet().stream()
              .allMatch(
                  code ->
                      Set.of("CREATED", "REPLAYED", "SLOT_UNAVAILABLE", "DATABASE_55P03")
                          .contains(code)),
          "Only scoped success, conflict or bounded SQL lock timeout is accepted.");
      if (replay) assertEquals(1, outcomes.getOrDefault("REPLAYED", 0));
      if (replay) {
        // Model an in-flight renewal that has already left another receiver before commit recovery.
        String nonce =
            sql.queryForObject(
                "SELECT nonce FROM admission_grants g JOIN users u ON u.id=g.actor_id WHERE u.username='pqc-contender-0'",
                String.class);
        sql.update(
            "UPDATE decision_clock SET last_observed=last_observed+interval '31 seconds' WHERE id=1");
        var actor =
            new io.github.gbalazsfalvi.slotkeeper.core.identity.Actor(
                DemoSeed.id("pqc-contender-0"));
        var intent =
            HoldIntent.of(
                actor, DemoSeed.id("harbor"), DemoSeed.id("harbor-oak"), slot, "pqc-contender-0");
        var renewal =
            java.util.concurrent.CompletableFuture.supplyAsync(
                () -> {
                  try {
                    return PqcRehearsalProcess.issue(issuer, intent);
                  } catch (Exception failed) {
                    throw new java.util.concurrent.CompletionException(failed);
                  }
                });
        var appSource =
            new DriverManagerDataSource(
                owner.getJdbcUrl(), "slotkeeper_app", "local-http-test-only");
        var reservations =
            new io.github.gbalazsfalvi.slotkeeper.core.reservation.ReservationService(
                new JdbcBookingUnitOfWork(appSource),
                io.github.gbalazsfalvi.slotkeeper.core.reservation.BookingPolicy.defaults());
        assertTrue(
            reservations
                .createHold(
                    actor, intent.workspaceId(), intent.roomId(), slot, "pqc-contender-0", null)
                .replayed());
        var primitive = new MlDsa65Signatures();
        var permit =
            new PermitCodec(
                    primitive, "urn:slotkeeper:issuer:local", "urn:slotkeeper:booking:local")
                .verify(
                    renewal.get(8, TimeUnit.SECONDS),
                    intent,
                    Map.of(
                        issuer.keyId,
                        primitive.readPublicKey(
                            Files.readAllBytes(issuer.material.resolve("receiver1/signing.pub")))));
        assertEquals(nonce, permit.nonce());
        assertTrue(
            reservations
                .createHold(
                    actor, intent.workspaceId(), intent.roomId(), slot, "pqc-contender-0", permit)
                .replayed());
        assertEquals(
            1,
            sql.queryForObject(
                "SELECT renewal_count FROM admission_grants g JOIN users u ON u.id=g.actor_id WHERE u.username='pqc-contender-0'",
                Integer.class));
      }
      var counts = new LinkedHashMap<String, Long>();
      for (String table :
          List.of("reservations", "idempotency_records", "admission_redemptions", "booking_events"))
        counts.put(table, sql.queryForObject("SELECT count(*) FROM " + table, Long.class));
      for (long count : counts.values()) assertEquals(1, count);
      long charged =
          sql.queryForObject(
              "SELECT count(*) FROM admission_grants g JOIN users u ON u.id=g.actor_id WHERE u.username LIKE 'pqc-contender-%'",
              Long.class);
      assertEquals(expectedActors, charged);
      long violations =
          sql.queryForObject(
              "SELECT count(*) FROM admission_redemptions d JOIN reservations r ON r.id=d.reservation_id WHERE d.actor_id<>r.owner_id OR d.workspace_id<>r.workspace_id OR NOT EXISTS(SELECT 1 FROM admission_grants g WHERE g.nonce=d.nonce AND g.actor_id=d.actor_id AND g.workspace_id=d.workspace_id AND g.key_digest=d.key_digest AND g.room_id=r.room_id AND g.start_at::timestamptz=r.start_at)",
              Long.class);
      assertEquals(0, violations);
      var observations = new LinkedHashMap<String, Number>();
      observations.put("admitted", expectedAdmissions);
      observations.put("workers", 2);
      observations.put("earlyRejections", early);
      observations.put("sqlPeakWaiters", peak);
      observations.put("overlappingWorkers", overlap);
      observations.put("chargedIntents", charged);
      observations.put("reservations", 1);
      observations.put("receipts", 1);
      observations.put("redemptions", 1);
      observations.put("events", 1);
      observations.put("invariantViolations", violations);
      observations.put("replayed", outcomes.getOrDefault("REPLAYED", 0));
      observations.put("slotConflicts", outcomes.getOrDefault("SLOT_UNAVAILABLE", 0));
      observations.put("databaseTimeouts", outcomes.getOrDefault("DATABASE_55P03", 0));
      PqcRehearsalProcess.record(replay ? "replay" : "contention", observations);
    } finally {
      PqcRehearsalProcess.stop(workers);
    }
  }

  @Test
  void stoppedAndDrainedReceiversRejectRemovedTrustAndAcceptReplacementTrust() throws Exception {
    var intent =
        HoldIntent.of(
            new Actor(DemoSeed.id("alex")),
            DemoSeed.id("harbor"),
            DemoSeed.id("harbor-oak"),
            slot,
            "cutover-original-intent");
    String oldGrant = PqcRehearsalProcess.issue(issuer, intent);
    var oldWorkers = PqcRehearsalProcess.startTrustPair(directory.resolve("old"), issuer);
    int residual = 0, removed = 0, replacement = 0;
    try {
      for (var worker : oldWorkers) assertTrue(worker.verify(oldGrant, intent));
      issuer.close();
      // File replacement alone cannot revoke a key already held by a running receiver.
      var newMaterial = directory.resolve("replacement-material");
      LocalMaterial.initialize(newMaterial, issuer.password.toCharArray());
      for (String identity : List.of("receiver1", "receiver2"))
        Files.copy(
            newMaterial.resolve(identity + "/signing.pub"),
            issuer.material.resolve(identity + "/signing.pub"),
            StandardCopyOption.REPLACE_EXISTING);
      for (var worker : oldWorkers) if (worker.verify(oldGrant, intent)) residual++;
      assertEquals(2, residual);
      for (var worker : oldWorkers) worker.close();
      assertTrue(oldWorkers.stream().noneMatch(PqcRehearsalProcess.TrustWorker::alive));
      issuer = TestIssuer.start(newMaterial, owner.getJdbcUrl(), "local-ml65-v2");
      var nextIntent =
          HoldIntent.of(
              new Actor(DemoSeed.id("alex")),
              DemoSeed.id("harbor"),
              DemoSeed.id("harbor-oak"),
              slot,
              "cutover-replacement-intent");
      String nextGrant = PqcRehearsalProcess.issue(issuer, nextIntent);
      var fresh = PqcRehearsalProcess.startTrustPair(directory.resolve("new"), issuer);
      try {
        for (var worker : fresh) {
          if (!worker.verify(oldGrant, intent)) removed++;
          if (worker.verify(nextGrant, nextIntent)) replacement++;
        }
        assertEquals(2, removed);
        assertEquals(2, replacement);
      } finally {
        for (var worker : fresh) worker.close();
      }
      PqcRehearsalProcess.record(
          "cutover",
          Map.of(
              "oldTrustAccepted",
              residual,
              "removedTrustRejected",
              removed,
              "newTrustAccepted",
              replacement,
              "workers",
              2));
    } finally {
      for (var worker : oldWorkers) worker.close();
    }
  }
}
