package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Path;
import java.sql.Timestamp;
import java.util.Random;
import java.util.concurrent.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

/** Actual HTTP timeout, blocked PostgreSQL write and three independent service acknowledgements. */
@Tag("docker")
class MeasurementBoundaryTest {
  @TempDir Path directory;

  @Test
  void aClientTimeoutCannotAdvanceTheClockOrSnapshotAnUnfinishedBooking() throws Exception {
    Path root = Path.of(System.getProperty("slotkeeper.checkout"));
    LocalDocker.requireLocal(root);
    try (var fixture =
        new MeasurementFixture(
            root,
            root.resolve(".local/fence-proof-" + java.util.UUID.randomUUID()),
            ComparisonArm.ML_DSA_65_BUDGET_ON)) {
      fixture.warm();
      fixture.prepare(1);
      String originalEpoch = fixture.epoch();
      var intent = fixture.intent(0, 0, "timeout-boundary-proof");
      try (var lock = fixture.database().owner().getDataSource().getConnection();
          var pool = Executors.newFixedThreadPool(2)) {
        lock.setAutoCommit(false);
        try (var statement =
            lock.prepareStatement(
                "SELECT id FROM slotkeeper.slots WHERE workspace_id=? AND room_id=? AND start_at=? FOR UPDATE")) {
          statement.setObject(1, intent.workspace());
          statement.setObject(2, intent.room());
          statement.setTimestamp(3, Timestamp.from(intent.start()));
          try (var rows = statement.executeQuery()) {
            assertTrue(rows.next());
          }
        }
        var client =
            pool.submit(
                () ->
                    fixture
                        .actors()
                        .getFirst()
                        .hold(intent, System.nanoTime(), 1200, new Random(17)));
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (fixture
                .database()
                .owner()
                .queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type='Lock' AND usename='slotkeeper_app'",
                    Long.class)
            == 0) {
          if (client.isDone() || System.nanoTime() > limit)
            fail("The actual receiver never reached the held SQL row.");
          Thread.sleep(10);
        }
        assertEquals(0, client.get(3, TimeUnit.SECONDS).status());
        var before = fixture.database().time();
        var advances =
            pool.submit(
                () -> {
                  fixture.advanceDecisionTo(before.plusSeconds(60));
                  return true;
                });
        try {
          assertThrows(TimeoutException.class, () -> advances.get(150, TimeUnit.MILLISECONDS));
          assertTrue(fixture.database().time().isBefore(before.plusSeconds(60)));
        } finally {
          lock.commit();
        }
        assertTrue(advances.get(10, TimeUnit.SECONDS));
        fixture.quiesce();
        assertEquals(
            1L,
            fixture
                .database()
                .owner()
                .queryForObject(
                    "SELECT count(*) FROM slotkeeper.admission_redemptions", Long.class));
        assertEquals(
            1L,
            fixture
                .database()
                .owner()
                .queryForObject("SELECT count(*) FROM slotkeeper.reservations", Long.class));
        assertEquals(3, fixture.acknowledgedServices());
        assertNotNull(fixture.observations().stages());
        fixture.prepare(1);
        assertEquals(
            0L,
            fixture
                .database()
                .owner()
                .queryForObject("SELECT count(*) FROM slotkeeper.reservations", Long.class));
        // A late previous-generation request has current authentication but cannot enter new data.
        String staleEpoch = originalEpoch;
        try (var staleHttp =
            new EpochHttpClient(java.net.http.HttpClient.newHttpClient(), () -> staleEpoch)) {
          var late =
              new BrowserActor(staleHttp, fixture.browserPort(), fixture.database().session(0));
          var stale =
              late.startHold(
                  fixture.intent(0, 0, "stale-generation"), System.nanoTime(), 250, new Random(2));
          // Probe the fence once. The workload loop retries even a correct 503 and can
          // overwrite it with a transport timeout in the last milliseconds of the budget.
          stale.attempt();
          assertFalse(late.hasUnacknowledgedExchange(), "Missing response to stale request");
          assertEquals(503, stale.lastStatus());
          assertEquals(
              0L,
              fixture
                  .database()
                  .owner()
                  .queryForObject("SELECT count(*) FROM slotkeeper.reservations", Long.class));
        }
        assertTrue(
            fixture
                .actors()
                .getFirst()
                .hold(
                    fixture.intent(0, 0, "current-generation"),
                    System.nanoTime(),
                    5000,
                    new Random(3))
                .successful());
      }
    }
  }

  @Test
  void detachedIssuerWorkMustCompleteBeforeItsSnapshotOrDatasetReset() throws Exception {
    Path root = Path.of(System.getProperty("slotkeeper.checkout"));
    Path owned = root.resolve(".local/issuer-fence-proof-" + java.util.UUID.randomUUID());
    LocalDocker.requireLocal(root);
    try (var fixture = new MeasurementFixture(root, owned, ComparisonArm.ML_DSA_65_BUDGET_ON)) {
      fixture.warm();
      fixture.prepare(1);
      long signingBefore = fixture.observations().stages().get("issuer").get("SIGN").calls();
      fixture.resume();
      var intent = fixture.intent(0, 0, "detached-issuer-proof");
      var subject =
          fixture
              .database()
              .owner()
              .queryForObject(
                  "SELECT id FROM slotkeeper.users WHERE username='measure-0'",
                  java.util.UUID.class);
      fixture
          .database()
          .owner()
          .update(
              "INSERT INTO slotkeeper.admission_guards(actor_id,workspace_id) VALUES(?,?)",
              subject,
              intent.workspace());
      var tls =
          io.github.gbalazsfalvi.slotkeeper.permit.PinnedTls.context(
              owned.resolve("material/receiver1/identity.p12"),
              owned.resolve("material/receiver1/trust.p12"),
              "synthetic-measurement-tls-only".toCharArray());
      try (var lock = fixture.database().owner().getDataSource().getConnection();
          var pool = Executors.newSingleThreadExecutor();
          var http = java.net.http.HttpClient.newBuilder().sslContext(tls).build()) {
        lock.setAutoCommit(false);
        try (var statement =
            lock.prepareStatement(
                "SELECT actor_id FROM slotkeeper.admission_guards WHERE actor_id=? AND workspace_id=? FOR UPDATE")) {
          statement.setObject(1, subject);
          statement.setObject(2, intent.workspace());
          try (var rows = statement.executeQuery()) {
            assertTrue(rows.next());
          }
        }
        var claims =
            io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent.of(
                new io.github.gbalazsfalvi.slotkeeper.core.identity.Actor(subject),
                intent.workspace(),
                intent.room(),
                intent.start(),
                intent.key());
        String json =
            tools.jackson.databind.json.JsonMapper.builder()
                .build()
                .writeValueAsString(java.util.Map.of("intent", claims, "allowRenewal", true));
        var request =
            java.net.http.HttpRequest.newBuilder(fixture.issuerEndpoint())
                .header(ServerWorkFence.HEADER, fixture.epoch())
                .header("Content-Type", "application/json")
                .POST(java.net.http.HttpRequest.BodyPublishers.ofString(json))
                .build();
        var pending = http.sendAsync(request, java.net.http.HttpResponse.BodyHandlers.discarding());
        long limit = System.nanoTime() + TimeUnit.SECONDS.toNanos(3);
        while (fixture
                .database()
                .owner()
                .queryForObject(
                    "SELECT count(*) FROM pg_stat_activity WHERE wait_event_type='Lock' AND usename='slotkeeper_issuer'",
                    Long.class)
            == 0) {
          if (pending.isDone() || System.nanoTime() > limit)
            fail("The real issuer never reached its held ledger guard.");
          Thread.sleep(10);
        }
        pending.cancel(true);
        // HttpClient may complete exceptionally while propagating cancellation, without retaining
        // CompletableFuture's isCancelled representation. The caller must still be terminal.
        assertTrue(pending.isDone());
        assertTrue(pending.isCompletedExceptionally());
        var drained =
            pool.submit(
                () -> {
                  fixture.quiesce();
                  return true;
                });
        try {
          assertThrows(TimeoutException.class, () -> drained.get(150, TimeUnit.MILLISECONDS));
        } finally {
          lock.commit();
        }
        assertTrue(drained.get(10, TimeUnit.SECONDS));
        assertEquals(3, fixture.acknowledgedServices());
        assertEquals(
            1L,
            fixture
                .database()
                .owner()
                .queryForObject("SELECT count(*) FROM slotkeeper.admission_grants", Long.class));
        var observed = fixture.observations();
        assertEquals(1, observed.stages().get("issuer").get("SIGN").calls() - signingBefore);
        fixture.prepare(1);
        assertEquals(
            0L,
            fixture
                .database()
                .owner()
                .queryForObject("SELECT count(*) FROM slotkeeper.admission_grants", Long.class));
      }
    }
  }
}
