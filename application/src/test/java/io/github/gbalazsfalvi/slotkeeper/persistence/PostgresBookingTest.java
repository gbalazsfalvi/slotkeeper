package io.github.gbalazsfalvi.slotkeeper.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.HikariDataSource;
import io.github.gbalazsfalvi.slotkeeper.core.ProblemCode;
import io.github.gbalazsfalvi.slotkeeper.core.RuleViolation;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import io.github.gbalazsfalvi.slotkeeper.support.FixtureOwners;
import java.time.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Real PostgreSQL integration checks; no in-memory substitute is used for locking claims. */
@Tag("docker")
class PostgresBookingTest {
  @Test
  void distinctSlotsInTheSameRoomDoNotWaitForEachOther() throws Exception {
    var secondSource = namedRuntime("slotkeeper-distinct-slot");
    var firstLocked = new java.util.concurrent.CountDownLatch(1);
    var releaseFirst = new java.util.concurrent.CountDownLatch(1);
    try (var firstUnit = new JdbcBookingUnitOfWork(runtime, sharedClock);
        var secondUnit = new JdbcBookingUnitOfWork(secondSource, sharedClock);
        var workers = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var first =
          workers.submit(
              () ->
                  firstUnit.execute(
                      transaction -> {
                        var slot = transaction.lockSlot(workspace, room, start);
                        firstLocked.countDown();
                        awaitRelease(releaseFirst);
                        return slot;
                      }));
      assertTrue(firstLocked.await(4, java.util.concurrent.TimeUnit.SECONDS));
      try {
        var second =
            workers.submit(
                () ->
                    secondUnit.execute(
                        transaction ->
                            transaction.lockSlot(workspace, room, start.plusSeconds(1800))));
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
        boolean blocked = false;
        while (!second.isDone() && !(blocked = lockWait("slotkeeper-distinct-slot"))) {
          assertTrue(System.nanoTime() < deadline, "The independent slot never completed.");
          Thread.sleep(10);
        }
        assertFalse(blocked, "A paused booking must not lock another slot in the same room.");
        assertEquals(
            start.plusSeconds(1800),
            second.get(4, java.util.concurrent.TimeUnit.SECONDS).startAt());
        assertFalse(first.isDone(), "The first transaction must still own its slot.");
      } finally {
        releaseFirst.countDown();
        first.get(5, java.util.concurrent.TimeUnit.SECONDS);
      }
    }
  }

  @org.junit.jupiter.params.ParameterizedTest
  @org.junit.jupiter.params.provider.ValueSource(strings = {"SAME_SLOT", "ROOM_DISABLE"})
  void bookingLocksStillExcludeSlotCompetitorsAndRoomChanges(String competitor) throws Exception {
    String application = "slotkeeper-room-competitor";
    var secondSource = namedRuntime(application);
    var firstLocked = new java.util.concurrent.CountDownLatch(1);
    var releaseFirst = new java.util.concurrent.CountDownLatch(1);
    try (var firstUnit = new JdbcBookingUnitOfWork(runtime, sharedClock);
        var secondUnit = new JdbcBookingUnitOfWork(secondSource, sharedClock);
        var workers = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var first =
          workers.submit(
              () ->
                  firstUnit.execute(
                      transaction -> {
                        transaction.lockSlot(workspace, room, start);
                        firstLocked.countDown();
                        awaitRelease(releaseFirst);
                        return true;
                      }));
      assertTrue(firstLocked.await(4, java.util.concurrent.TimeUnit.SECONDS));
      var second =
          workers.submit(
              () -> {
                if (competitor.equals("ROOM_DISABLE"))
                  return new JdbcTemplate(secondSource)
                          .update(
                              "UPDATE rooms SET enabled=false WHERE workspace_id=? AND id=?",
                              workspace,
                              room)
                      == 1;
                return secondUnit.execute(
                    transaction -> transaction.lockSlot(workspace, room, start).room().enabled());
              });
      try {
        long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
        while (!lockWait(application)) {
          assertFalse(second.isDone(), "The competitor bypassed required booking protection.");
          assertTrue(System.nanoTime() < deadline, "The competitor never reached its SQL lock.");
          Thread.sleep(10);
        }
        assertTrue(sql.queryForObject("SELECT enabled FROM rooms WHERE id=?", Boolean.class, room));
      } finally {
        releaseFirst.countDown();
        first.get(5, java.util.concurrent.TimeUnit.SECONDS);
      }
      assertTrue(second.get(5, java.util.concurrent.TimeUnit.SECONDS));
      if (competitor.equals("ROOM_DISABLE")) {
        var permit = TestPermits.issue(owner, alex, workspace, room, start, "after-room-disabled");
        assertEquals(
            ProblemCode.INVALID_STATE,
            assertThrows(
                    RuleViolation.class,
                    () ->
                        service.createHold(
                            alex, workspace, room, start, "after-room-disabled", permit))
                .code());
        assertEquals(0, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
        assertEquals(
            0, sql.queryForObject("SELECT count(*) FROM admission_redemptions", Integer.class));
      }
    }
  }

  private DriverManagerDataSource namedRuntime(String application) {
    return new DriverManagerDataSource(
        runtime.getUrl() + "&ApplicationName=" + application,
        runtime.getUsername(),
        runtime.getPassword());
  }

  private boolean lockWait(String application) {
    return Boolean.TRUE.equals(
        sql.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE application_name=? AND wait_event_type='Lock')",
            Boolean.class,
            application));
  }

  private static void awaitRelease(java.util.concurrent.CountDownLatch release) {
    try {
      if (!release.await(8, java.util.concurrent.TimeUnit.SECONDS))
        throw new AssertionError("The controlled booking transaction was not released.");
    } catch (InterruptedException interrupted) {
      Thread.currentThread().interrupt();
      throw new AssertionError("The controlled booking transaction was interrupted.", interrupted);
    }
  }

  @Test
  void redemptionRetentionCannotShortenItsTenMinuteProtection() {
    var permit = TestPermits.issue(owner, alex, workspace, room, start, "retention-booking");
    service.createHold(alex, workspace, room, start, "retention-booking", permit);
    var deadline =
        sql.queryForObject("SELECT retained_until FROM admission_redemptions", OffsetDateTime.class)
            .toInstant();
    var app = new JdbcTemplate(runtime);
    sql.update(
        "UPDATE decision_clock SET last_observed=?",
        deadline.minusNanos(1000).atOffset(ZoneOffset.UTC));
    assertEquals(
        0, app.queryForObject("SELECT slotkeeper.purge_admission_redemptions()", Integer.class));
    sql.update("UPDATE decision_clock SET last_observed=?", deadline.atOffset(ZoneOffset.UTC));
    assertEquals(
        1, app.queryForObject("SELECT slotkeeper.purge_admission_redemptions()", Integer.class));
    assertFalse(
        app.queryForObject(
            "SELECT has_table_privilege(current_user,'admission_redemptions','DELETE')",
            Boolean.class));
    assertEquals(1, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
    assertEquals(
        ProblemCode.ADMISSION_EXPIRED,
        assertThrows(RuleViolation.class, () -> permit.requireLiveAt(deadline)).code());
  }

  @Test
  void aSpentNonceCannotCreateADifferentEffectAndTheWholeWriteRollsBack() {
    var firstPermit = TestPermits.issue(owner, alex, workspace, room, start, "nonce-first-intent");
    var first = service.createHold(alex, workspace, room, start, "nonce-first-intent", firstPermit);
    service.cancel(alex, workspace, first.id());
    var secondIntent =
        io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent.of(
            alex, workspace, room, start.plusSeconds(1800), "nonce-second-intent");
    var forgedIssuerBug =
        new io.github.gbalazsfalvi.slotkeeper.core.admission.HoldPermit(
            firstPermit.issuer(),
            firstPermit.keyId(),
            firstPermit.nonce(),
            secondIntent,
            firstPermit.issuedAt(),
            firstPermit.expiresAt());
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () ->
                    service.createHold(
                        alex,
                        workspace,
                        room,
                        start.plusSeconds(1800),
                        "nonce-second-intent",
                        forgedIssuerBug))
            .code());
    assertEquals(1, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
    assertEquals(
        1, sql.queryForObject("SELECT count(*) FROM admission_redemptions", Integer.class));
    assertEquals(1, sql.queryForObject("SELECT count(*) FROM idempotency_records", Integer.class));
    assertEquals(2, sql.queryForObject("SELECT count(*) FROM booking_events", Integer.class));
    assertEquals(
        0,
        sql.queryForObject(
            "SELECT count(*) FROM slots WHERE assigned_reservation_id IS NOT NULL", Integer.class));
    assertTrue(
        sql.queryForObject(
            "SELECT retained_until>=redeemed_at+interval '10 minutes' FROM admission_redemptions",
            Boolean.class));
  }

  @Test
  void permitExpiryDuringAnObservedSqlLockWaitHasZeroPartialEffects() throws Exception {
    var permit = TestPermits.issue(owner, alex, workspace, room, start, "permit-lock-expiry");
    var blockedSource =
        new DriverManagerDataSource(
            runtime.getUrl() + "&ApplicationName=slotkeeper-permit-blocked",
            runtime.getUsername(),
            runtime.getPassword());
    var waiting =
        new ReservationService(
            new JdbcBookingUnitOfWork(blockedSource, sharedClock), BookingPolicy.defaults());
    try (var blocker = owner.getConnection();
        var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
      blocker.setAutoCommit(false);
      try (var statement =
          blocker.prepareStatement(
              "SELECT id FROM slots WHERE workspace_id=? AND room_id=? AND start_at=? FOR UPDATE")) {
        statement.setObject(1, workspace);
        statement.setObject(2, room);
        statement.setObject(3, start.atOffset(ZoneOffset.UTC));
        try (var rows = statement.executeQuery()) {
          assertTrue(rows.next());
        }
      }
      var result =
          pool.submit(
              () ->
                  assertThrows(
                      RuleViolation.class,
                      () ->
                          waiting.createHold(
                              alex, workspace, room, start, "permit-lock-expiry", permit)));
      long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(4);
      while (!Boolean.TRUE.equals(
          sql.queryForObject(
              "SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE application_name='slotkeeper-permit-blocked' AND wait_event_type='Lock')",
              Boolean.class))) {
        assertFalse(result.isDone());
        assertTrue(System.nanoTime() < deadline);
        Thread.sleep(10);
      }
      sql.update(
          "UPDATE decision_clock SET last_observed=greatest(last_observed,?)",
          Instant.ofEpochSecond(permit.expiresAt()).atOffset(ZoneOffset.UTC));
      blocker.commit();
      assertEquals(
          ProblemCode.ADMISSION_EXPIRED,
          result.get(8, java.util.concurrent.TimeUnit.SECONDS).code());
    }
    for (String table :
        java.util.List.of(
            "reservations", "admission_redemptions", "idempotency_records", "booking_events"))
      assertEquals(0, sql.queryForObject("SELECT count(*) FROM " + table, Integer.class));
  }

  private static final PostgreSQLContainer POSTGRES =
      new PostgreSQLContainer(
              org.testcontainers.utility.DockerImageName.parse(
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
                              new com.github.dockerjava.api.model.ExposedPort(5432))))
          .withDatabaseName("slotkeeper_test");
  private static HikariDataSource owner;
  private static DriverManagerDataSource runtime;
  private JdbcTemplate sql;
  private ReservationService service;
  private DatabaseTime sharedClock;
  private UUID workspace;
  private UUID room;
  private Actor alex;
  private Instant start;

  @BeforeAll
  static void database() {
    POSTGRES.start();
    String jdbc =
        POSTGRES.getJdbcUrl()
            + (POSTGRES.getJdbcUrl().contains("?") ? "&" : "?")
            + "currentSchema=slotkeeper";
    owner = FixtureOwners.open(jdbc, POSTGRES.getUsername(), POSTGRES.getPassword());
    JdbcTemplate admin = new JdbcTemplate(owner);
    admin.execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD 'local-test-only'");
    new JdbcTemplate(owner).execute("CREATE ROLE slotkeeper_issuer NOLOGIN");
    Flyway.configure()
        .dataSource(owner)
        .defaultSchema("slotkeeper")
        .schemas("slotkeeper")
        .load()
        .migrate();
    runtime = new DriverManagerDataSource(jdbc, "slotkeeper_app", "local-test-only");
  }

  @AfterAll
  static void stop() {
    if (owner != null) owner.close();
    POSTGRES.stop();
  }

  @BeforeEach
  void fixture() {
    sql = new JdbcTemplate(owner);
    sql.execute(
        "TRUNCATE booking_events, idempotency_records, actor_booking_guards, reservations, slots, rooms, workspace_memberships, users, workspaces, decision_clock CASCADE");
    sql.update("INSERT INTO decision_clock(id,last_observed) VALUES(1,clock_timestamp())");
    DemoSeed.populate(owner);
    workspace = DemoSeed.id("harbor");
    room = DemoSeed.id("harbor-oak");
    alex = new Actor(DemoSeed.id("alex"));
    start =
        LocalDate.now(ZoneId.of("Europe/Budapest"))
            .plusDays(1)
            .atTime(10, 0)
            .atZone(ZoneId.of("Europe/Budapest"))
            .toInstant();
    sharedClock = new DatabaseTime(runtime);
    service =
        new ReservationService(
            new JdbcBookingUnitOfWork(runtime, sharedClock), BookingPolicy.defaults());
  }

  @AfterEach
  void closeFixtureClock() {
    if (sharedClock != null) sharedClock.close();
  }

  @Nested
  class SlotAlerts {
    private final Actor morgan = new Actor(DemoSeed.id("morgan"));
    private final Actor jordan = new Actor(DemoSeed.id("jordan"));
    private SlotAlertStore alerts;
    private ReleaseOutbox queue;

    @BeforeEach
    void connect() {
      alerts = new SlotAlertStore(runtime, sharedClock);
      queue = new ReleaseOutbox(runtime);
    }

    private ReservationView hold(String key) {
      return service.createHold(
          alex,
          workspace,
          room,
          start,
          key,
          TestPermits.issue(owner, alex, workspace, room, start, key));
    }

    private String state(Actor member) {
      return alerts.inbox(member, workspace).getFirst().state().name();
    }

    @Test
    void twoWorkersCanRecoverOneExpiredLeaseWithOnlyOneVisibleEffect() throws Exception {
      var booking = hold("expired-lease");
      alerts.watch(morgan, workspace, room, start);
      sql.update(
          "UPDATE decision_clock SET last_observed=?",
          booking.expiresAt().atOffset(ZoneOffset.UTC));
      assertEquals(1, new ExpiryWorker(runtime, sharedClock).expireBatch());
      var original = queue.claim().orElseThrow();
      assertTrue(queue.claim().isEmpty());
      sql.update(
          "UPDATE slot_alert_outbox SET next_attempt_at=clock_timestamp()-interval '1 second'");
      try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
        var one = pool.submit(queue::claim);
        var two = pool.submit(queue::claim);
        assertEquals(
            java.util.List.of(original),
            java.util.stream.Stream.concat(
                    one.get(5, java.util.concurrent.TimeUnit.SECONDS).stream(),
                    two.get(5, java.util.concurrent.TimeUnit.SECONDS).stream())
                .toList());
        var first = pool.submit(() -> queue.deliver(original.slotId(), original.eventId()));
        var second = pool.submit(() -> queue.deliver(original.slotId(), original.eventId()));
        assertEquals(
            1,
            first.get(5, java.util.concurrent.TimeUnit.SECONDS)
                + second.get(5, java.util.concurrent.TimeUnit.SECONDS));
      }
      assertEquals("OPEN", state(morgan));
      sql.update("UPDATE decision_clock SET last_observed=?", start.atOffset(ZoneOffset.UTC));
      assertTrue(alerts.inbox(morgan, workspace).isEmpty());
      assertEquals(1, queue.retirePast(sharedClock.now()));
      assertEquals(0, sql.queryForObject("SELECT count(*) FROM slot_alerts", Integer.class));
    }

    @Test
    void offlineBrokerDoesNotRetainDeadAlertsOrDiscardLiveOnes() {
      var booking = hold("offline-broker");
      alerts.watch(morgan, workspace, room, start);
      service.cancel(alex, workspace, booking.id());
      assertEquals(0, queue.retirePast(start.minusSeconds(1)));
      assertEquals("PENDING", state(morgan));
      assertEquals(2, queue.retirePast(start));
      assertTrue(queue.claim().isEmpty());
      assertEquals(2, sql.queryForObject("SELECT count(*) FROM booking_events", Integer.class));
    }

    @Test
    void concurrentSubscriptionsShareOneIdAndCannotExceedThePerMemberLimit() throws Exception {
      var slotTime = start;
      for (int i = 0; i < 9; i++) {
        String key = "alert-limit-" + i;
        service.createHold(
            alex,
            workspace,
            room,
            slotTime,
            key,
            TestPermits.issue(owner, alex, workspace, room, slotTime, key));
        if (i < 7) alerts.watch(morgan, workspace, room, slotTime);
        slotTime = slotTime.plusSeconds(1800);
        // Keep the original hold cap. Simulate the passage of booking time in this isolated
        // fixture.
        if (i < 7)
          sql.update(
              "UPDATE decision_clock SET last_observed=last_observed+interval '121 seconds'");
      }
      try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
        Instant last = start.plusSeconds(1800L * 8);
        var a = pool.submit(() -> alerts.watch(morgan, workspace, room, last));
        var b = pool.submit(() -> alerts.watch(morgan, workspace, room, last));
        assertEquals(
            a.get(5, java.util.concurrent.TimeUnit.SECONDS),
            b.get(5, java.util.concurrent.TimeUnit.SECONDS));
      }
      assertEquals(8, alerts.inbox(morgan, workspace).size());
      assertEquals(
          ProblemCode.QUOTA_EXCEEDED,
          assertThrows(
                  RuleViolation.class,
                  () -> alerts.watch(morgan, workspace, room, start.plusSeconds(1800L * 7)))
              .code());
      assertEquals(8, sql.queryForObject("SELECT count(*) FROM slot_alerts", Integer.class));
    }

    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(booleans = {true, false})
    void subscriptionAndReleaseSerializeOnTheSameSlot(boolean watchFirst) throws Exception {
      var booking = hold("watch-release-serialization");
      var application = "slotkeeper-watch-race";
      var competitor = namedRuntime(application);
      var otherInbox = new SlotAlertStore(competitor, sharedClock);
      var boundary =
          new org.springframework.transaction.support.TransactionTemplate(
              new org.springframework.jdbc.support.JdbcTransactionManager(runtime));
      try (var otherUnit = new JdbcBookingUnitOfWork(competitor, sharedClock);
          var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
        var otherService = new ReservationService(otherUnit, BookingPolicy.defaults());
        // Hold the first transaction open until PostgreSQL itself observes the second waiting.
        var pending =
            boundary.execute(
                status -> {
                  if (watchFirst) alerts.watch(morgan, workspace, room, start);
                  else service.cancel(alex, workspace, booking.id());
                  var next =
                      pool.submit(
                          () -> {
                            if (watchFirst) otherService.cancel(alex, workspace, booking.id());
                            else
                              assertEquals(
                                  ProblemCode.INVALID_STATE,
                                  assertThrows(
                                          RuleViolation.class,
                                          () -> otherInbox.watch(morgan, workspace, room, start))
                                      .code());
                          });
                  long deadline =
                      System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
                  while (!lockWait(application)) {
                    assertFalse(
                        next.isDone(), "A release and registration crossed without serializing");
                    assertTrue(
                        System.nanoTime() < deadline,
                        "The second transaction did not reach the slot");
                    java.util.concurrent.locks.LockSupport.parkNanos(10_000_000L);
                  }
                  return next;
                });
        pending.get(5, java.util.concurrent.TimeUnit.SECONDS);
      }
      if (watchFirst) {
        var release = queue.claim().orElseThrow();
        assertEquals(1, queue.deliver(release.slotId(), release.eventId()));
        assertEquals("OPEN", state(morgan));
      } else {
        assertTrue(alerts.inbox(morgan, workspace).isEmpty());
        assertTrue(queue.claim().isEmpty());
      }
    }

    @Test
    void onlyOneDeliveryPerWatcherEvenAfterDuplicateRequestsAndBrokerReplay() {
      var booking = hold("watched-assignment");
      var id = alerts.watch(morgan, workspace, room, start);
      assertEquals(id, alerts.watch(morgan, workspace, room, start));
      alerts.watch(jordan, workspace, room, start);
      assertEquals("WATCHING", state(morgan));
      assertTrue(queue.claim().isEmpty());
      service.confirm(alex, workspace, booking.id(), "keep-watched-assignment");
      assertTrue(queue.claim().isEmpty());
      service.cancel(alex, workspace, booking.id());
      assertEquals("PENDING", state(morgan));
      var release = queue.claim().orElseThrow();
      assertTrue(queue.claim().isEmpty(), "A second publisher must respect the first lease");
      assertEquals(0, queue.deliver(UUID.randomUUID(), release.eventId()));
      assertEquals(2, queue.deliver(release.slotId(), release.eventId()));
      assertEquals(0, queue.deliver(release.slotId(), release.eventId()));
      assertEquals("OPEN", state(morgan));
      assertEquals("OPEN", state(jordan));
      assertTrue(queue.claim().isEmpty());
      assertEquals(1, alerts.inbox(morgan, workspace).size());
      assertTrue(alerts.inbox(alex, workspace).isEmpty());
      hold("taken-before-click");
      assertEquals("TAKEN", state(morgan));
      assertNotEquals(id, alerts.watch(morgan, workspace, room, start));
      assertEquals("WATCHING", state(morgan));
      assertEquals(0, queue.deliver(release.slotId(), release.eventId()));
      assertEquals("WATCHING", state(morgan));
    }

    @Test
    void lateReleaseCannotNotifyAReplacementWatchOrARevokedMember() {
      var booking = hold("first-watched-assignment");
      alerts.watch(morgan, workspace, room, start);
      alerts.watch(jordan, workspace, room, start);
      service.cancel(alex, workspace, booking.id());
      var release = queue.claim().orElseThrow();
      hold("second-watched-assignment");
      alerts.watch(morgan, workspace, room, start);
      sql.update(
          "UPDATE workspace_memberships SET active=false WHERE workspace_id=? AND user_id=?",
          workspace,
          jordan.userId());
      assertEquals(0, queue.deliver(release.slotId(), release.eventId()));
      assertEquals("WATCHING", state(morgan));
      assertThrows(RuleViolation.class, () -> alerts.inbox(jordan, workspace));
      assertEquals(0, sql.queryForObject("SELECT count(*) FROM slot_alert_outbox", Integer.class));
    }

    @Test
    void rollbackCannotLeakAReleaseAndDismissalCannotCrossAnOwnerBoundary() {
      var booking = hold("rolled-back-assignment");
      var id = alerts.watch(morgan, workspace, room, start);
      assertThrows(RuleViolation.class, () -> alerts.watch(alex, workspace, room, start));
      assertThrows(RuleViolation.class, () -> alerts.dismiss(alex, workspace, id));
      assertThrows(RuleViolation.class, () -> alerts.dismiss(morgan, DemoSeed.id("studio"), id));
      var tx =
          new org.springframework.transaction.support.TransactionTemplate(
              new org.springframework.jdbc.support.JdbcTransactionManager(runtime));
      tx.executeWithoutResult(
          status -> {
            service.cancel(alex, workspace, booking.id());
            assertTrue(queue.claim().isPresent());
            status.setRollbackOnly();
          });
      assertTrue(queue.claim().isEmpty());
      assertEquals("WATCHING", state(morgan));
      alerts.dismiss(morgan, workspace, id);
      service.cancel(alex, workspace, booking.id());
      assertTrue(queue.claim().isEmpty(), "Releases with no audience stay off Kafka");
    }
  }

  @Test
  void durableRetryConflictAndNonRefundableQuota() {
    ReservationView first =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "first-request",
            TestPermits.issue(owner, alex, workspace, room, start, "first-request"));
    ReservationView retry =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "first-request",
            TestPermits.issue(owner, alex, workspace, room, start, "first-request"));
    assertEquals(first.id(), retry.id());
    assertTrue(retry.replayed());
    assertEquals(
        ProblemCode.IDEMPOTENCY_CONFLICT,
        assertThrows(
                RuleViolation.class,
                () ->
                    service.createHold(
                        alex,
                        workspace,
                        room,
                        start.plusSeconds(1800),
                        "first-request",
                        TestPermits.issue(
                            owner,
                            alex,
                            workspace,
                            room,
                            start.plusSeconds(1800),
                            "first-request")))
            .code());
    service.confirm(alex, workspace, first.id(), "first-confirm");
    service.cancel(alex, workspace, first.id());
    assertEquals(
        ReservationStatus.CANCELLED,
        service.confirm(alex, workspace, first.id(), "first-confirm").status());
    assertEquals(
        1,
        sql.queryForObject(
            "SELECT count(*) FROM reservations WHERE confirmed_at IS NOT NULL", Integer.class));
    assertEquals(3, sql.queryForObject("SELECT count(*) FROM booking_events", Integer.class));
  }

  @Test
  void capacityAndActorAllowanceAreDurable() {
    service.createHold(
        alex,
        workspace,
        room,
        start,
        "hold-first-one",
        TestPermits.issue(owner, alex, workspace, room, start, "hold-first-one"));
    assertEquals(
        ProblemCode.SLOT_UNAVAILABLE,
        assertThrows(
                RuleViolation.class,
                () ->
                    service.createHold(
                        new Actor(DemoSeed.id("morgan")),
                        workspace,
                        room,
                        start,
                        "other-first-one",
                        TestPermits.issue(
                            owner,
                            new Actor(DemoSeed.id("morgan")),
                            workspace,
                            room,
                            start,
                            "other-first-one")))
            .code());
    service.createHold(
        alex,
        workspace,
        room,
        start.plusSeconds(1800),
        "hold-second-one",
        TestPermits.issue(
            owner, alex, workspace, room, start.plusSeconds(1800), "hold-second-one"));
    assertEquals(
        ProblemCode.QUOTA_EXCEEDED,
        assertThrows(
                RuleViolation.class,
                () ->
                    service.createHold(
                        alex,
                        workspace,
                        room,
                        start.plusSeconds(3600),
                        "hold-third-one",
                        TestPermits.issue(
                            owner,
                            alex,
                            workspace,
                            room,
                            start.plusSeconds(3600),
                            "hold-third-one")))
            .code());
    assertEquals(2, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
  }

  @Test
  void foreignScopeAndOwnerAreNotVisible() {
    ReservationView hold =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "private-hold-one",
            TestPermits.issue(owner, alex, workspace, room, start, "private-hold-one"));
    assertEquals(
        ProblemCode.NOT_FOUND,
        assertThrows(
                RuleViolation.class,
                () -> service.get(new Actor(DemoSeed.id("morgan")), workspace, hold.id()))
            .code());
    assertEquals(
        ProblemCode.NOT_FOUND,
        assertThrows(
                RuleViolation.class,
                () ->
                    service.createHold(
                        alex,
                        DemoSeed.id("studio"),
                        room,
                        start,
                        "foreign-hold-one",
                        TestPermits.issue(
                            owner, alex, DemoSeed.id("studio"), room, start, "foreign-hold-one")))
            .code());
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            sql.update(
                "UPDATE slots SET assigned_reservation_id=? WHERE workspace_id=?",
                hold.id(),
                DemoSeed.id("studio")));
  }

  @Test
  void runtimeCannotRewriteEventsOrSchema() {
    JdbcTemplate app = new JdbcTemplate(runtime);
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> app.update("DELETE FROM booking_events"));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> app.execute("CREATE TABLE forbidden_table(id integer)"));
  }

  @Test
  void queriesRecheckMembershipRatherThanTrustingAStaleSession() {
    JdbcBookingQueries queries = new JdbcBookingQueries(runtime, sharedClock);
    assertEquals(1, queries.workspaces(alex).size());
    assertEquals(
        16,
        queries
            .availability(
                alex, workspace, room, start.atZone(ZoneId.of("Europe/Budapest")).toLocalDate())
            .slots()
            .size());
    sql.update("UPDATE workspace_memberships SET active=false WHERE user_id=?", alex.userId());
    assertEquals(
        ProblemCode.NOT_FOUND,
        assertThrows(RuleViolation.class, () -> queries.rooms(alex, workspace)).code());
  }

  @RepeatedTest(5)
  void aLockWaitMustNotFreezeTheConfirmationClock() throws Exception {
    ReservationView hold =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "lock-clock-hold",
            TestPermits.issue(owner, alex, workspace, room, start, "lock-clock-hold"));
    // Advance only the isolated fixture's logical clock; never wait for or change a VM clock.
    sql.update(
        "UPDATE reservations SET expires_at=greatest(clock_timestamp(),created_at)+interval '60 seconds' WHERE id=?",
        hold.id());
    DriverManagerDataSource blockedSource =
        new DriverManagerDataSource(
            runtime.getUrl() + "&ApplicationName=slotkeeper-expiry-blocked",
            runtime.getUsername(),
            runtime.getPassword());
    ReservationService waitingService =
        new ReservationService(
            new JdbcBookingUnitOfWork(blockedSource, sharedClock), BookingPolicy.defaults());
    try (var blocker = owner.getConnection();
        var pool = java.util.concurrent.Executors.newSingleThreadExecutor()) {
      blocker.setAutoCommit(false);
      try (var statement =
          blocker.prepareStatement(
              "SELECT id FROM slots WHERE workspace_id=? AND room_id=? AND start_at=? FOR UPDATE")) {
        statement.setObject(1, workspace);
        statement.setObject(2, room);
        statement.setObject(3, start.atOffset(ZoneOffset.UTC));
        try (var rows = statement.executeQuery()) {
          assertTrue(rows.next());
        }
      }
      var result =
          pool.submit(
              () ->
                  assertThrows(
                      RuleViolation.class,
                      () ->
                          waitingService.confirm(
                              alex, workspace, hold.id(), "lock-clock-confirm")));
      long waitDeadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(8);
      while (!Boolean.TRUE.equals(
          sql.queryForObject(
              "SELECT EXISTS(SELECT 1 FROM pg_stat_activity WHERE application_name='slotkeeper-expiry-blocked' AND wait_event_type='Lock')",
              Boolean.class))) {
        assertFalse(result.isDone(), "Confirmation must reach the blocked SQL decision.");
        assertTrue(System.nanoTime() < waitDeadline, "Confirmation never reached its SQL lock.");
        Thread.sleep(20);
      }
      // The waiter has already begun. A pre-lock timestamp would now be stale.
      sql.update(
          "UPDATE decision_clock SET last_observed=greatest(last_observed,(SELECT expires_at FROM reservations WHERE id=?)) WHERE id=1",
          hold.id());
      assertTrue(
          sql.queryForObject(
              "SELECT last_observed>=expires_at FROM decision_clock CROSS JOIN reservations WHERE reservations.id=?",
              Boolean.class,
              hold.id()),
          "Expiry must already be a durable observation.");
      blocker.commit();
      RuleViolation observed = result.get(10, java.util.concurrent.TimeUnit.SECONDS);
      assertEquals(
          ProblemCode.HOLD_EXPIRED,
          observed.code(),
          java.util.Arrays.toString(observed.getStackTrace()));
      assertNull(
          sql.queryForObject(
              "SELECT confirmed_at FROM reservations WHERE id=?", OffsetDateTime.class, hold.id()));
    }
  }

  @Test
  void staleCancellationCannotReleaseANewAssignment() {
    ReservationView old =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "old-reservation",
            TestPermits.issue(owner, alex, workspace, room, start, "old-reservation"));
    service.cancel(alex, workspace, old.id());
    ReservationView replacement =
        service.createHold(
            new Actor(DemoSeed.id("morgan")),
            workspace,
            room,
            start,
            "new-reservation",
            TestPermits.issue(
                owner,
                new Actor(DemoSeed.id("morgan")),
                workspace,
                room,
                start,
                "new-reservation"));
    service.cancel(alex, workspace, old.id());
    assertEquals(
        replacement.id(),
        sql.queryForObject(
            "SELECT assigned_reservation_id FROM slots WHERE workspace_id=? AND room_id=? AND start_at=?",
            UUID.class,
            workspace,
            room,
            start.atOffset(ZoneOffset.UTC)));
  }

  @Test
  void failedTransactionRollsBackEveryEffectIncludingRetryAndEvent() {
    JdbcBookingUnitOfWork delegate = new JdbcBookingUnitOfWork(runtime, sharedClock);
    BookingUnitOfWork failed =
        new BookingUnitOfWork() {
          @Override
          public <T> T execute(java.util.function.Function<BookingTransaction, T> work) {
            return delegate.execute(
                tx -> {
                  work.apply(tx);
                  throw new IllegalStateException("Injected post-effect rollback.");
                });
          }
        };
    assertThrows(
        IllegalStateException.class,
        () ->
            new ReservationService(failed, BookingPolicy.defaults())
                .createHold(
                    alex,
                    workspace,
                    room,
                    start,
                    "rollback-request",
                    TestPermits.issue(owner, alex, workspace, room, start, "rollback-request")));
    for (String table : new String[] {"reservations", "idempotency_records", "booking_events"})
      assertEquals(0, sql.queryForObject("SELECT count(*) FROM " + table, Integer.class));
    assertEquals(
        0,
        sql.queryForObject(
            "SELECT count(*) FROM slots WHERE assigned_reservation_id IS NOT NULL", Integer.class));
  }

  @Test
  void cancellationDoesNotRefundTheDailyConfirmationAllowance() {
    for (int i = 0; i < 4; i++) {
      ReservationView hold =
          service.createHold(
              alex,
              workspace,
              room,
              start.plusSeconds(i * 1800L),
              "quota-hold-" + i,
              TestPermits.issue(
                  owner, alex, workspace, room, start.plusSeconds(i * 1800L), "quota-hold-" + i));
      service.confirm(alex, workspace, hold.id(), "quota-confirm-" + i);
      service.cancel(alex, workspace, hold.id());
    }
    assertEquals(
        ProblemCode.QUOTA_EXCEEDED,
        assertThrows(
                RuleViolation.class,
                () ->
                    service.createHold(
                        alex,
                        workspace,
                        room,
                        start.plusSeconds(7200),
                        "quota-fifth-hold",
                        TestPermits.issue(
                            owner,
                            alex,
                            workspace,
                            room,
                            start.plusSeconds(7200),
                            "quota-fifth-hold")))
            .code());
  }

  @Test
  void oneHundredAttemptsFromTwoIndependentProcessesHaveExactlyOneWinner(
      @org.junit.jupiter.api.io.TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.ON_SUCCESS)
          java.nio.file.Path directory)
      throws Exception {
    for (int i = 0; i < 100; i++) {
      UUID actor = DemoSeed.id("contender-" + i);
      sql.update(
          "INSERT INTO users(id,username,display_name,password_hash) SELECT ?,?,? ,password_hash FROM users WHERE id=?",
          actor,
          "contender-" + i,
          "Contender",
          alex.userId());
      sql.update(
          "INSERT INTO workspace_memberships(workspace_id,user_id,role) VALUES(?,?,'MEMBER')",
          workspace,
          actor);
    }
    String classpath = System.getProperty("slotkeeper.test.classpath").replace('\\', '/');
    java.nio.file.Path arguments = directory.resolve("java.args");
    java.nio.file.Files.writeString(
        arguments,
        "-Xmx128m\n-classpath\n\"" + classpath + "\"\n" + ContentionWorker.class.getName() + "\n");
    java.util.List<Process> processes = new java.util.ArrayList<>();
    Instant began = Instant.now();
    try {
      for (int worker = 0; worker < 2; worker++) {
        ProcessBuilder process =
            new ProcessBuilder(
                java.nio.file.Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "@" + arguments,
                Integer.toString(worker),
                directory.toString());
        process.environment().put("SK_TEST_DB_URL", runtime.getUrl());
        process.environment().put("SK_TEST_DB_USER", runtime.getUsername());
        process.environment().put("SK_TEST_DB_PASSWORD", runtime.getPassword());
        process.environment().put("SK_TEST_SLOT", start.toString());
        processes.add(
            process
                .redirectErrorStream(true)
                .redirectOutput(directory.resolve("worker-" + worker + ".log").toFile())
                .start());
      }
      Instant deadline = Instant.now().plusSeconds(35);
      while (!java.nio.file.Files.exists(directory.resolve("ready-0"))
          || !java.nio.file.Files.exists(directory.resolve("ready-1"))) {
        assertTrue(
            Instant.now().isBefore(deadline), "Independent workers did not reach the barrier.");
        for (Process process : processes)
          assertTrue(process.isAlive(), "Worker exited before the start barrier.");
        Thread.sleep(25);
      }
      java.nio.file.Files.writeString(directory.resolve("start"), "start");
      for (Process process : processes) {
        assertTrue(process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS));
        assertEquals(
            0,
            process.exitValue(),
            "Independent worker failed; inspect private synthetic log in " + directory);
      }
      java.util.Map<String, Long> outcomes = new java.util.TreeMap<>();
      for (int worker = 0; worker < 2; worker++)
        for (String outcome :
            java.nio.file.Files.readAllLines(directory.resolve("outcomes-" + worker)))
          outcomes.merge(outcome, 1L, Long::sum);
      int active =
          sql.queryForObject(
              "SELECT count(*) FROM slots WHERE assigned_reservation_id IS NOT NULL",
              Integer.class);
      int reservations = sql.queryForObject("SELECT count(*) FROM reservations", Integer.class);
      assertEquals(java.util.Map.of("CREATED", 1L, "SLOT_UNAVAILABLE", 99L), outcomes);
      assertEquals(1, active);
      assertEquals(1, reservations);
      var evidence = new java.util.LinkedHashMap<String, Object>();
      evidence.put("kind", "DATABASE_CONTENTION");
      evidence.put("attempts", 100);
      evidence.put("workers", 2);
      evidence.put("processIds", processes.stream().map(Process::pid).toList());
      evidence.put("outcomes", outcomes);
      evidence.put("activeAssignments", active);
      evidence.put("distinctReservations", reservations);
      evidence.put("startedAt", began.toString());
      evidence.put("finishedAt", Instant.now().toString());
      evidence.put("revision", System.getenv().getOrDefault("SLOTKEEPER_REVISION", "working-tree"));
      evidence.put("result", "PASS");
      java.nio.file.Path output =
          java.nio.file.Path.of(
              System.getenv()
                  .getOrDefault(
                      "SLOTKEEPER_CONTENTION_OUTPUT", "build/evidence/database-contention.json"));
      java.nio.file.Files.createDirectories(output.toAbsolutePath().getParent());
      java.nio.file.Files.writeString(
          output, new tools.jackson.databind.json.JsonMapper().writeValueAsString(evidence));
    } finally {
      for (Process process : processes) {
        if (process.isAlive()) process.destroyForcibly();
        process.waitFor(5, java.util.concurrent.TimeUnit.SECONDS);
      }
    }
  }

  @Test
  void concurrentRetriesCommitOneResourceAndOneEvent() throws Exception {
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var barrier = new java.util.concurrent.CyclicBarrier(2);
      java.util.concurrent.Callable<ReservationView> request =
          () -> {
            barrier.await();
            return service.createHold(
                alex,
                workspace,
                room,
                start,
                "shared-retry-key",
                TestPermits.issue(owner, alex, workspace, room, start, "shared-retry-key"));
          };
      var first = pool.submit(request);
      var second = pool.submit(request);
      ReservationView a = first.get(15, java.util.concurrent.TimeUnit.SECONDS),
          b = second.get(15, java.util.concurrent.TimeUnit.SECONDS);
      assertEquals(a.id(), b.id());
      assertNotEquals(a.replayed(), b.replayed());
      assertEquals(1, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
      assertEquals(1, sql.queryForObject("SELECT count(*) FROM booking_events", Integer.class));
      assertEquals(
          1, sql.queryForObject("SELECT count(*) FROM idempotency_records", Integer.class));
    }
  }

  @Test
  void concurrentExpiryWorkersApplyOneEventAndReleaseOnlyTheMatchingAssignment() throws Exception {
    ReservationView hold =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "expiry-worker-key",
            TestPermits.issue(owner, alex, workspace, room, start, "expiry-worker-key"));
    sql.update(
        "UPDATE reservations SET created_at=clock_timestamp()-interval '10 seconds',expires_at=clock_timestamp()-interval '1 second' WHERE id=?",
        hold.id());
    try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      var first = pool.submit(() -> new ExpiryWorker(runtime, sharedClock).expireBatch());
      var second = pool.submit(() -> new ExpiryWorker(runtime, sharedClock).expireBatch());
      assertEquals(
          1,
          first.get(10, java.util.concurrent.TimeUnit.SECONDS)
              + second.get(10, java.util.concurrent.TimeUnit.SECONDS));
    }
    assertEquals(
        "EXPIRED",
        sql.queryForObject("SELECT status FROM reservations WHERE id=?", String.class, hold.id()));
    assertEquals(
        1,
        sql.queryForObject(
            "SELECT count(*) FROM booking_events WHERE kind='EXPIRED'", Integer.class));
    ReservationView replacement =
        service.createHold(
            new Actor(DemoSeed.id("morgan")),
            workspace,
            room,
            start,
            "expiry-replacement-key",
            TestPermits.issue(
                owner,
                new Actor(DemoSeed.id("morgan")),
                workspace,
                room,
                start,
                "expiry-replacement-key"));
    assertEquals(0, new ExpiryWorker(runtime, sharedClock).expireBatch());
    assertEquals(
        replacement.id(),
        sql.queryForObject(
            "SELECT assigned_reservation_id FROM slots WHERE workspace_id=? AND room_id=? AND start_at=?",
            UUID.class,
            workspace,
            room,
            start.atOffset(ZoneOffset.UTC)));
  }

  @Test
  void expirySkipsABusyRoomBeforeAcquiringAnySlotLock() throws Exception {
    ReservationView held =
        service.createHold(
            alex,
            workspace,
            room,
            start,
            "busy-room-expiry",
            TestPermits.issue(owner, alex, workspace, room, start, "busy-room-expiry"));
    sql.update(
        "UPDATE reservations SET created_at=clock_timestamp()-interval '10 seconds',expires_at=clock_timestamp()-interval '1 second' WHERE id=?",
        held.id());
    try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        var blocker = owner.getConnection()) {
      blocker.setAutoCommit(false);
      try (var statement =
          blocker.prepareStatement(
              "SELECT id FROM rooms WHERE workspace_id=? AND id=? FOR UPDATE")) {
        statement.setObject(1, workspace);
        statement.setObject(2, room);
        try (var rows = statement.executeQuery()) {
          assertTrue(rows.next());
        }
      }
      var result = pool.submit(() -> new ExpiryWorker(runtime, sharedClock).expireBatch());
      try {
        assertEquals(0, result.get(2, java.util.concurrent.TimeUnit.SECONDS));
      } finally {
        blocker.rollback();
      }
    }
    assertEquals(
        "HELD",
        sql.queryForObject("SELECT status FROM reservations WHERE id=?", String.class, held.id()));
    assertEquals(1, new ExpiryWorker(runtime, sharedClock).expireBatch());
  }
}
