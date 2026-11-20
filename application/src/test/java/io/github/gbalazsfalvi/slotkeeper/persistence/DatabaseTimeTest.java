package io.github.gbalazsfalvi.slotkeeper.persistence;

import static org.junit.jupiter.api.Assertions.*;

import com.zaxxer.hikari.*;
import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import io.github.gbalazsfalvi.slotkeeper.support.FixtureOwners;
import java.time.*;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Deterministic PostgreSQL clock-fault fixtures never change the host or container system clock.
 */
@Tag("docker")
class DatabaseTimeTest {
  private static final PostgreSQLContainer POSTGRES =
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
  private static HikariDataSource owner;
  private static DriverManagerDataSource runtime;
  private JdbcTemplate sql;
  private ReservationService service;
  private DatabaseTime sharedClock;
  private final UUID workspace = DemoSeed.id("harbor"), room = DemoSeed.id("harbor-oak");
  private final Actor actor = new Actor(DemoSeed.id("alex"));
  private Instant slot;

  @BeforeAll
  static void database() {
    POSTGRES.start();
    String url = POSTGRES.getJdbcUrl() + "&currentSchema=slotkeeper";
    owner = FixtureOwners.open(url, POSTGRES.getUsername(), POSTGRES.getPassword());
    new JdbcTemplate(owner)
        .execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD 'local-clock-test-only'");
    new JdbcTemplate(owner).execute("CREATE ROLE slotkeeper_issuer NOLOGIN");
    Flyway.configure()
        .dataSource(owner)
        .defaultSchema("slotkeeper")
        .schemas("slotkeeper")
        .load()
        .migrate();
    runtime = new DriverManagerDataSource(url, "slotkeeper_app", "local-clock-test-only");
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
        "TRUNCATE booking_events,idempotency_records,actor_booking_guards,reservations,slots,rooms,workspace_memberships,users,workspaces,decision_clock CASCADE");
    sql.update("INSERT INTO decision_clock(id,last_observed) VALUES(1,clock_timestamp())");
    DemoSeed.populate(owner);
    sharedClock = new DatabaseTime(runtime);
    service =
        new ReservationService(
            new JdbcBookingUnitOfWork(runtime, sharedClock), BookingPolicy.defaults());
    slot =
        LocalDate.now(ZoneId.of("Europe/Budapest"))
            .plusDays(1)
            .atTime(10, 0)
            .atZone(ZoneId.of("Europe/Budapest"))
            .toInstant();
  }

  @AfterEach
  void releaseClock() {
    if (sharedClock != null) sharedClock.close();
  }

  @Test
  void aPastObservationAheadOfWallTimeDoesNotBreakHoldConfirmOrCancel() {
    Instant previous =
        sql.queryForObject(
                "UPDATE decision_clock SET last_observed=GREATEST(last_observed,clock_timestamp())"
                    + "+interval '45 seconds' WHERE id=1 RETURNING last_observed",
                OffsetDateTime.class)
            .toInstant();
    // The fixture advances from the recorded decision time even when wall time trails it.
    Instant known =
        sql.queryForObject(
                "UPDATE decision_clock SET last_observed=GREATEST(last_observed,clock_timestamp())"
                    + "+interval '5 seconds' WHERE id=1 RETURNING last_observed",
                OffsetDateTime.class)
            .toInstant();
    assertFalse(known.isBefore(previous.plusSeconds(5)));
    ReservationView held =
        service.createHold(
            actor,
            workspace,
            room,
            slot,
            "clock-fault-hold",
            TestPermits.issue(owner, actor, workspace, room, slot, "clock-fault-hold"));
    assertFalse(held.createdAt().isBefore(known));
    ReservationView confirmed = service.confirm(actor, workspace, held.id(), "clock-fault-confirm");
    assertEquals(ReservationStatus.CONFIRMED, confirmed.status());
    assertFalse(confirmed.confirmedAt().isBefore(held.createdAt()));
    assertEquals(ReservationStatus.CANCELLED, service.cancel(actor, workspace, held.id()).status());
    assertFalse(sharedClock.now().isBefore(confirmed.confirmedAt()));
    assertEquals(120, Duration.between(held.createdAt(), held.expiresAt()).toSeconds());
  }

  @Test
  void anObservedExpiredHoldCannotReviveWhenWallTimeTrailsTheFence() {
    ReservationView held =
        service.createHold(
            actor,
            workspace,
            room,
            slot,
            "expiry-fence-hold",
            TestPermits.issue(owner, actor, workspace, room, slot, "expiry-fence-hold"));
    sql.update(
        "UPDATE decision_clock SET last_observed=? WHERE id=1",
        held.expiresAt().plusSeconds(1).atOffset(ZoneOffset.UTC));
    assertEquals(ReservationStatus.EXPIRED, service.get(actor, workspace, held.id()).status());
    // The stored row is still HELD: this proves durable observation, not only physical cleanup.
    assertEquals(
        "HELD",
        sql.queryForObject("SELECT status FROM reservations WHERE id=?", String.class, held.id()));
    assertEquals(
        ProblemCode.HOLD_EXPIRED,
        assertThrows(
                RuleViolation.class,
                () -> service.confirm(actor, workspace, held.id(), "expired-fence-confirm"))
            .code());
    var availability =
        new JdbcBookingQueries(runtime, sharedClock)
            .availability(
                actor, workspace, room, slot.atZone(ZoneId.of("Europe/Budapest")).toLocalDate());
    assertEquals(
        BookingQueries.AvailabilityStatus.AVAILABLE,
        availability.slots().stream()
            .filter(s -> s.startAt().equals(slot))
            .findFirst()
            .orElseThrow()
            .availability());
  }

  @Test
  void timeObservationSurvivesABusinessRollback() {
    sql.execute("TRUNCATE decision_clock");
    sql.update("INSERT INTO decision_clock VALUES(1,clock_timestamp()-interval '20 seconds')");
    Instant before = stored();
    assertThrows(
        IllegalStateException.class,
        () ->
            new JdbcBookingUnitOfWork(runtime, sharedClock)
                .execute(
                    tx -> {
                      tx.now();
                      throw new IllegalStateException("Injected business rollback.");
                    }));
    assertTrue(stored().isAfter(before));
    assertEquals(0, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
  }

  @Test
  void runtimeCannotRegressOrRemoveTheSingleton() {
    JdbcTemplate app = new JdbcTemplate(runtime);
    assertThrows(
        org.springframework.dao.DataIntegrityViolationException.class,
        () ->
            app.update(
                "UPDATE decision_clock SET last_observed=last_observed-interval '1 second' WHERE id=1"));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> app.update("DELETE FROM decision_clock"));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> app.update("INSERT INTO decision_clock VALUES(2,clock_timestamp())"));
  }

  @Test
  void aFullyOccupiedPrimaryPoolDoesNotStarveTheClockConnection() {
    HikariConfig config = new HikariConfig();
    config.setJdbcUrl(runtime.getUrl());
    config.setUsername(runtime.getUsername());
    config.setPassword(runtime.getPassword());
    config.setMaximumPoolSize(1);
    config.setMinimumIdle(0);
    config.setConnectionTimeout(1000);
    try (HikariDataSource pool = new HikariDataSource(config);
        var unit = new JdbcBookingUnitOfWork(pool)) {
      var pooledService = new ReservationService(unit, BookingPolicy.defaults());
      assertTimeoutPreemptively(
          Duration.ofSeconds(5),
          () ->
              assertEquals(
                  ReservationStatus.HELD,
                  pooledService
                      .createHold(
                          actor,
                          workspace,
                          room,
                          slot,
                          "one-connection-pool",
                          TestPermits.issue(
                              owner, actor, workspace, room, slot, "one-connection-pool"))
                      .status()));
    }
  }

  @Test
  void clockPermissionFailureHasNoWallTimeFallback() {
    sql.execute("REVOKE UPDATE(last_observed) ON decision_clock FROM slotkeeper_app");
    try {
      assertEquals(
          ProblemCode.SERVICE_UNAVAILABLE,
          assertThrows(RuleViolation.class, sharedClock::now).code());
    } finally {
      sql.execute("GRANT UPDATE(last_observed) ON decision_clock TO slotkeeper_app");
    }
  }

  @Test
  void repeatedClockObservationsReuseAtMostTwoDatabaseBackends() {
    installClockBackendAudit();
    try {
      try (var observedClock = new DatabaseTime(runtime)) {
        Instant previous = stored();
        for (int index = 0; index < 40; index++) {
          Instant next = observedClock.now();
          assertFalse(next.isBefore(previous));
          previous = next;
        }
        assertEquals(
            40,
            sql.queryForObject("SELECT count(*) FROM clock_backend_observations", Integer.class));
        int backends =
            sql.queryForObject(
                "SELECT count(DISTINCT backend_pid) FROM clock_backend_observations",
                Integer.class);
        System.out.printf("Clock reuse: observations=40, physicalBackends=%d%n", backends);
        assertTrue(
            backends <= 2, "Forty clock observations used " + backends + " physical backends.");
      }
    } finally {
      removeClockBackendAudit();
    }
  }

  @Test
  void aClosedClockReleasesItsConnectionsAndNeverReturnsCachedTime() throws Exception {
    installClockBackendAudit();
    try {
      var observedClock = new DatabaseTime(runtime);
      observedClock.now();
      observedClock.close();
      observedClock.close();
      assertAuditedBackendsClosed();
      assertEquals(
          ProblemCode.SERVICE_UNAVAILABLE,
          assertThrows(RuleViolation.class, observedClock::now).code());
      assertEquals(1, new JdbcTemplate(runtime).queryForObject("SELECT 1", Integer.class));
    } finally {
      removeClockBackendAudit();
    }
  }

  @Test
  void closingDuringFirstPoolInitializationReleasesTheCreatedBackend() throws Exception {
    installClockBackendAudit();
    var observedClock = new DatabaseTime(runtime);
    var sourceField = DatabaseTime.class.getDeclaredField("independentConnections");
    sourceField.setAccessible(true);
    var source = (HikariDataSource) sourceField.get(observedClock);
    var observerThread = new java.util.concurrent.atomic.AtomicReference<Thread>();
    var closerThread = new java.util.concurrent.atomic.AtomicReference<Thread>();
    try (var workers = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      java.util.concurrent.Future<Instant> observation;
      java.util.concurrent.Future<?> closing;
      // Hikari's real lazy-init monitor pauses acquisition after its initial closed check.
      // This controls the dependency race without replacing JDBC, time, or the shutdown outcome.
      synchronized (source) {
        observation =
            workers.submit(
                () -> {
                  observerThread.set(Thread.currentThread());
                  return observedClock.now();
                });
        awaitClockCondition(
            () -> {
              Thread thread = observerThread.get();
              if (thread == null) return false;
              var info =
                  java.lang.management.ManagementFactory.getThreadMXBean()
                      .getThreadInfo(thread.threadId());
              return info != null
                  && info.getThreadState() == Thread.State.BLOCKED
                  && info.getLockInfo() != null
                  && info.getLockInfo().getIdentityHashCode() == System.identityHashCode(source);
            },
            "The first observation never reached the paused Hikari initialization.");
        closing =
            workers.submit(
                () -> {
                  closerThread.set(Thread.currentThread());
                  observedClock.close();
                });
        awaitClockCondition(
            () -> {
              Thread thread = closerThread.get();
              return closing.isDone()
                  || (thread != null
                      && (thread.getState() == Thread.State.BLOCKED
                          || thread.getState() == Thread.State.WAITING
                          || thread.getState() == Thread.State.TIMED_WAITING));
            },
            "Shutdown never overlapped the controlled first acquisition.");
      }
      assertNotNull(observation.get(6, java.util.concurrent.TimeUnit.SECONDS));
      closing.get(6, java.util.concurrent.TimeUnit.SECONDS);
      observedClock.close();
      assertEquals(
          ProblemCode.SERVICE_UNAVAILABLE,
          assertThrows(RuleViolation.class, observedClock::now).code());
      assertEquals(
          1, sql.queryForObject("SELECT count(*) FROM clock_backend_observations", Integer.class));
      assertAuditedBackendsClosed();
    } finally {
      observedClock.close();
      // The RED version's missed pool cannot be reclaimed by another DataSource.close().
      // Explicitly release that pinned-dependency resource after, never before, the assertion.
      var pool = (com.zaxxer.hikari.pool.HikariPool) source.getHikariPoolMXBean();
      if (pool != null && pool.poolState != com.zaxxer.hikari.pool.HikariPool.POOL_SHUTDOWN)
        pool.shutdown();
      removeClockBackendAudit();
    }
  }

  @Test
  void bothObservationPositionsReachSqlConcurrently() throws Exception {
    try (var blocker = owner.getConnection();
        var observedClock = new DatabaseTime(runtime);
        var workers = java.util.concurrent.Executors.newFixedThreadPool(2)) {
      blocker.setAutoCommit(false);
      try (var statement =
              blocker.prepareStatement("SELECT id FROM decision_clock WHERE id=1 FOR UPDATE");
          var rows = statement.executeQuery()) {
        assertTrue(rows.next());
      }
      var first = workers.submit(observedClock::now);
      var second = workers.submit(observedClock::now);
      try {
        awaitClockCondition(
            () ->
                sql.queryForObject(
                        "SELECT count(*) FROM pg_stat_activity WHERE application_name='slotkeeper-clock' AND wait_event_type='Lock'",
                        Integer.class)
                    == 2,
            "Both independent observation positions must reach PostgreSQL before either completes.");
      } finally {
        blocker.rollback();
      }
      assertNotNull(first.get(5, java.util.concurrent.TimeUnit.SECONDS));
      assertNotNull(second.get(5, java.util.concurrent.TimeUnit.SECONDS));
    }
  }

  private static void awaitClockCondition(
      java.util.function.BooleanSupplier condition, String failure) throws InterruptedException {
    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(2);
    while (!condition.getAsBoolean()) {
      assertTrue(System.nanoTime() < deadline, failure);
      Thread.sleep(5);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"unit", "queries", "expiry"})
  void standaloneAdaptersReleaseOnlyTheClockTheyOwn(String kind) throws Exception {
    installClockBackendAudit();
    try {
      try (AutoCloseable adapter =
          switch (kind) {
            case "unit" -> new JdbcBookingUnitOfWork(runtime);
            case "queries" -> new JdbcBookingQueries(runtime);
            case "expiry" -> new ExpiryWorker(runtime);
            default -> throw new IllegalArgumentException("Unknown literal fixture.");
          }) {
        observeThrough(adapter);
      }
      assertTrue(
          sql.queryForObject("SELECT count(*) FROM clock_backend_observations", Integer.class) > 0);
      assertAuditedBackendsClosed();
    } finally {
      removeClockBackendAudit();
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"unit", "queries", "expiry"})
  void closingAnAdapterDoesNotCloseItsSuppliedSharedClock(String kind) throws Exception {
    try (var shared = new DatabaseTime(runtime)) {
      Instant before = shared.now();
      try (AutoCloseable adapter =
          switch (kind) {
            case "unit" -> new JdbcBookingUnitOfWork(runtime, shared);
            case "queries" -> new JdbcBookingQueries(runtime, shared);
            case "expiry" -> new ExpiryWorker(runtime, shared);
            default -> throw new IllegalArgumentException("Unknown literal fixture.");
          }) {
        observeThrough(adapter);
      }
      assertFalse(shared.now().isBefore(before));
    }
  }

  @Test
  void theProductContextClosesItsSharedClockButLeavesTheExternalSourceUsable() {
    DatabaseTime managed;
    try (var context =
        new org.springframework.context.annotation.AnnotationConfigApplicationContext()) {
      context.registerBean(javax.sql.DataSource.class, () -> runtime);
      context.register(io.github.gbalazsfalvi.slotkeeper.config.ProductConfiguration.class);
      context.refresh();
      managed = context.getBean(DatabaseTime.class);
      managed.now();
    }
    assertEquals(
        ProblemCode.SERVICE_UNAVAILABLE, assertThrows(RuleViolation.class, managed::now).code());
    assertEquals(1, new JdbcTemplate(runtime).queryForObject("SELECT 1", Integer.class));
  }

  private void observeThrough(AutoCloseable adapter) {
    if (adapter instanceof JdbcBookingUnitOfWork unit) unit.execute(tx -> tx.now());
    else if (adapter instanceof JdbcBookingQueries queries)
      queries.availability(
          actor, workspace, room, slot.atZone(ZoneId.of("Europe/Budapest")).toLocalDate());
    else if (adapter instanceof ExpiryWorker expiry) assertEquals(0, expiry.expireBatch());
    else fail("Unknown concrete clock owner.");
  }

  private void assertAuditedBackendsClosed() throws Exception {
    String count =
        "SELECT count(*) FROM pg_stat_activity WHERE pid IN (SELECT backend_pid FROM clock_backend_observations)";
    long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(3);
    while (sql.queryForObject(count, Integer.class) != 0 && System.nanoTime() < deadline)
      Thread.sleep(10);
    assertEquals(0, sql.queryForObject(count, Integer.class));
  }

  private void installClockBackendAudit() {
    sql.execute("CREATE TABLE clock_backend_observations(backend_pid integer NOT NULL)");
    sql.execute(
        """
        CREATE FUNCTION record_clock_backend() RETURNS trigger
        LANGUAGE plpgsql SECURITY DEFINER SET search_path=pg_catalog,slotkeeper AS $$
        BEGIN
          INSERT INTO slotkeeper.clock_backend_observations VALUES(pg_backend_pid());
          RETURN NEW;
        END
        $$
        """);
    sql.execute(
        "CREATE TRIGGER clock_backend_audit AFTER UPDATE ON decision_clock FOR EACH ROW EXECUTE FUNCTION record_clock_backend()");
  }

  private void removeClockBackendAudit() {
    sql.execute("DROP TRIGGER clock_backend_audit ON decision_clock");
    sql.execute("DROP FUNCTION record_clock_backend()");
    sql.execute("DROP TABLE clock_backend_observations");
  }

  private Instant stored() {
    return sql.queryForObject(
            "SELECT last_observed FROM decision_clock WHERE id=1", OffsetDateTime.class)
        .toInstant();
  }

  @Test
  void upgradingV1BootstrapsCommittedHistoryButExcludesFutureDeadlines() {
    sql.execute("CREATE DATABASE slotkeeper_bootstrap");
    String url =
        POSTGRES
                .getJdbcUrl()
                .replace("/" + POSTGRES.getDatabaseName() + "?", "/slotkeeper_bootstrap?")
            + "&currentSchema=slotkeeper";
    assertTrue(url.contains("/slotkeeper_bootstrap?"));
    DriverManagerDataSource source =
        new DriverManagerDataSource(url, POSTGRES.getUsername(), POSTGRES.getPassword());
    Flyway.configure()
        .dataSource(source)
        .defaultSchema("slotkeeper")
        .schemas("slotkeeper")
        .target("001")
        .load()
        .migrate();
    JdbcTemplate fixture = new JdbcTemplate(source);
    UUID person = UUID.randomUUID(),
        workspaceId = UUID.randomUUID(),
        roomId = UUID.randomUUID(),
        slotId = UUID.randomUUID(),
        reservationId = UUID.randomUUID();
    Instant created =
        fixture
            .queryForObject("SELECT clock_timestamp()", OffsetDateTime.class)
            .toInstant()
            .plusSeconds(10);
    fixture.update(
        "INSERT INTO users(id,username,display_name,password_hash) VALUES(?,'bootstrap','Synthetic bootstrap','unused-fixture-hash')",
        person);
    fixture.update(
        "INSERT INTO workspaces(id,name,time_zone) VALUES(?,'Bootstrap','Europe/Budapest')",
        workspaceId);
    fixture.update(
        "INSERT INTO workspace_memberships(workspace_id,user_id,role) VALUES(?,?,'MEMBER')",
        workspaceId,
        person);
    fixture.update(
        "INSERT INTO rooms(id,workspace_id,name,description) VALUES(?,?,'Fixture','')",
        roomId,
        workspaceId);
    fixture.update(
        "INSERT INTO slots(id,workspace_id,room_id,start_at,end_at) VALUES(?,?,?,?,?)",
        slotId,
        workspaceId,
        roomId,
        slot.atOffset(ZoneOffset.UTC),
        slot.plusSeconds(1800).atOffset(ZoneOffset.UTC));
    fixture.update(
        "INSERT INTO reservations(id,workspace_id,room_id,slot_id,owner_id,start_at,end_at,status,created_at,expires_at,confirmed_at) VALUES(?,?,?,?,?,?,?,'CANCELLED',?,?,?)",
        reservationId,
        workspaceId,
        roomId,
        slotId,
        person,
        slot.atOffset(ZoneOffset.UTC),
        slot.plusSeconds(1800).atOffset(ZoneOffset.UTC),
        created.atOffset(ZoneOffset.UTC),
        created.plusSeconds(120).atOffset(ZoneOffset.UTC),
        created.plusSeconds(1).atOffset(ZoneOffset.UTC));
    int offset = 0;
    for (String kind : new String[] {"HOLD_CREATED", "CONFIRMED", "CANCELLED"})
      fixture.update(
          "INSERT INTO booking_events(id,workspace_id,kind,reservation_id,actor_id,room_id,occurred_at) VALUES(?,?,?,?,?,?,?)",
          UUID.randomUUID(),
          workspaceId,
          kind,
          reservationId,
          person,
          roomId,
          created.plusSeconds(offset++).atOffset(ZoneOffset.UTC));
    Flyway.configure()
        .dataSource(source)
        .defaultSchema("slotkeeper")
        .schemas("slotkeeper")
        .load()
        .migrate();
    Instant observed;
    try (var observedClock = new DatabaseTime(source)) {
      observed = observedClock.now();
    }
    assertFalse(observed.isBefore(created.plusSeconds(2)));
    assertTrue(
        observed.isBefore(created.plusSeconds(120)),
        "A hold deadline must not seed decision time.");
    assertTrue(observed.isBefore(slot), "A future slot start must not seed decision time.");
  }

  @Test
  void aBlockedClockRowFailsWithinTheQueryBudgetWithoutReturningAnOldValue() throws Exception {
    try (var pool = java.util.concurrent.Executors.newSingleThreadExecutor();
        var blocker = owner.getConnection()) {
      blocker.setAutoCommit(false);
      try (var statement =
          blocker.prepareStatement("SELECT id FROM decision_clock WHERE id=1 FOR UPDATE")) {
        try (var rows = statement.executeQuery()) {
          assertTrue(rows.next());
        }
      }
      var observed = pool.submit(() -> assertThrows(RuleViolation.class, sharedClock::now).code());
      try {
        assertEquals(
            ProblemCode.RESOURCE_BUSY, observed.get(5, java.util.concurrent.TimeUnit.SECONDS));
      } finally {
        blocker.rollback();
      }
    }
  }
}
