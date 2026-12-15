package io.github.gbalazsfalvi.slotkeeper.http;

import static org.junit.jupiter.api.Assertions.*;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.zaxxer.hikari.HikariDataSource;
import io.github.gbalazsfalvi.slotkeeper.SlotkeeperApplication;
import io.github.gbalazsfalvi.slotkeeper.core.ProblemCode;
import io.github.gbalazsfalvi.slotkeeper.core.RuleViolation;
import io.github.gbalazsfalvi.slotkeeper.persistence.DemoSeed;
import io.github.gbalazsfalvi.slotkeeper.security.ApiProblems;
import io.github.gbalazsfalvi.slotkeeper.security.JdbcRateLimiter;
import io.github.gbalazsfalvi.slotkeeper.support.FixtureOwners;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.sql.DataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.slf4j.LoggerFactory;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DelegatingDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Actual HTTP, PostgreSQL and shared-session checks; assertions do not mock the security chain. */
@Tag("docker")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class HttpSecurityTest {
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
  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static HikariDataSource owner;
  private static JdbcTemplate sql;
  private static ConfigurableApplicationContext first, second;
  private static String origin, otherOrigin;
  private static final ListAppender<ILoggingEvent> FAILURE_TYPES = new ListAppender<>();
  private static final UUID HARBOR = DemoSeed.id("harbor"),
      STUDIO = DemoSeed.id("studio"),
      OAK = DemoSeed.id("harbor-oak");
  private Browser browser;

  @Test
  @Order(-1000)
  void fixtureOwnerQueriesReuseAtMostTwoDatabaseBackends() throws Exception {
    Set<Integer> backends = new HashSet<>();
    // Calendar seeding holds one outer query connection while it inserts slots through another.
    try (var held = owner.getConnection();
        var statement = held.createStatement();
        var rows = statement.executeQuery("SELECT pg_backend_pid()")) {
      assertTrue(rows.next());
      backends.add(rows.getInt(1));
      for (int index = 0; index < 40; index++)
        backends.add(sql.queryForObject("SELECT pg_backend_pid()", Integer.class));
    }
    System.out.printf("Fixture owner reuse: queries=41, physicalBackends=%d%n", backends.size());
    assertTrue(
        backends.size() <= 2,
        "Forty fixture queries plus one held connection used "
            + backends.size()
            + " physical backends.");
  }

  @Test
  void aHistoricalV1ReceiptDoesNotRequireANewPermitOrAnotherEffect() throws Exception {
    browser.login(origin, "alex");
    var actor = new io.github.gbalazsfalvi.slotkeeper.core.identity.Actor(DemoSeed.id("alex"));
    var start =
        LocalDate.now(ZoneId.of("Europe/Budapest"))
            .plusDays(1)
            .atTime(10, 0)
            .atZone(ZoneId.of("Europe/Budapest"))
            .toInstant();
    String key = "historical-v1-receipt";
    var existing =
        new io.github.gbalazsfalvi.slotkeeper.persistence.JdbcBookingUnitOfWork(owner)
            .execute(
                tx -> {
                  var scope =
                      new io.github.gbalazsfalvi.slotkeeper.core.reservation.IdempotencyScope(
                          HARBOR,
                          actor.userId(),
                          io.github.gbalazsfalvi.slotkeeper.core.reservation.IdempotencyScope
                              .Operation.CREATE_HOLD,
                          key);
                  var entry =
                      tx.lockIdempotency(
                          scope,
                          io.github.gbalazsfalvi.slotkeeper.core.reservation.RequestFingerprint
                              .hold(HARBOR, actor.userId(), OAK, start));
                  tx.lockActor(HARBOR, actor.userId());
                  var slot = tx.lockSlot(HARBOR, OAK, start);
                  var now = tx.now();
                  var held =
                      io.github.gbalazsfalvi.slotkeeper.core.reservation.Reservation.hold(
                          UUID.randomUUID(),
                          HARBOR,
                          OAK,
                          actor.userId(),
                          start,
                          now,
                          Duration.ofSeconds(120));
                  tx.save(held);
                  tx.assignSlot(HARBOR, slot.id(), held.id());
                  tx.completeIdempotency(entry, held.id());
                  tx.append(
                      new io.github.gbalazsfalvi.slotkeeper.core.reservation.BookingEvent(
                          UUID.randomUUID(),
                          HARBOR,
                          io.github.gbalazsfalvi.slotkeeper.core.reservation.BookingEvent.Kind
                              .HOLD_CREATED,
                          held.id(),
                          actor.userId(),
                          OAK,
                          now));
                  return held.id();
                });
    var replay =
        browser.post(otherOrigin, "/api/workspaces/" + HARBOR + "/holds", holdBody(0), key, true);
    assertEquals(200, replay.statusCode(), replay.body());
    assertEquals(existing.toString(), JSON.readTree(replay.body()).path("id").asString());
    assertEquals(0, sql.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
    assertEquals(
        0, sql.queryForObject("SELECT count(*) FROM admission_redemptions", Integer.class));
    assertEquals(1, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
    assertEquals(1, sql.queryForObject("SELECT count(*) FROM booking_events", Integer.class));
  }

  @Test
  void cancellingDoesNotRefundSignedApprovalBudgetAcrossReceivers() throws Exception {
    browser.login(origin, "alex");
    String path = "/api/workspaces/" + HARBOR;
    for (int i = 0; i < 3; i++) {
      var held =
          browser.post(
              i % 2 == 0 ? origin : otherOrigin,
              path + "/holds",
              holdBody(i),
              "nonrefundable-" + i,
              true);
      assertEquals(201, held.statusCode(), held.body());
      var id = JSON.readTree(held.body()).path("id").asString();
      assertEquals(
          200,
          browser
              .post(origin, path + "/reservations/" + id + "/cancel", "{}", null, true)
              .statusCode());
    }
    var denied =
        browser.post(otherOrigin, path + "/holds", holdBody(3), "nonrefundable-fourth", true);
    assertEquals(429, denied.statusCode(), denied.body());
    assertEquals("ADMISSION_LIMITED", JSON.readTree(denied.body()).path("code").asString());
    assertTrue(Integer.parseInt(denied.headers().firstValue("Retry-After").orElseThrow()) <= 600);
    assertEquals(3, sql.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
  }

  @Test
  @Order(Integer.MAX_VALUE - 1)
  void lostResponseReplaysAfterPermitExpiryAndIssuerOutageButRevocationStillWins()
      throws Exception {
    browser.login(origin, "alex");
    String path = "/api/workspaces/" + HARBOR + "/holds";
    var committed = browser.post(origin, path, holdBody(0), "outage-receipt-key", true);
    assertEquals(201, committed.statusCode(), committed.body());
    var id = JSON.readTree(committed.body()).path("id").asString();
    sql.update("UPDATE decision_clock SET last_observed=last_observed+interval '31 seconds'");
    issuer.close();
    try {
      var replay = browser.post(otherOrigin, path, holdBody(0), "outage-receipt-key", true);
      assertEquals(200, replay.statusCode(), replay.body());
      assertEquals(id, JSON.readTree(replay.body()).path("id").asString());
      assertEquals(
          409,
          browser.post(otherOrigin, path, holdBody(1), "outage-receipt-key", true).statusCode());
      assertEquals(
          503, browser.post(origin, path, holdBody(1), "outage-fresh-key", true).statusCode());
      sql.update(
          "UPDATE workspace_memberships SET active=false WHERE workspace_id=? AND user_id=?",
          HARBOR,
          DemoSeed.id("alex"));
      assertEquals(
          404,
          browser.post(otherOrigin, path, holdBody(0), "outage-receipt-key", true).statusCode());
      for (String table :
          List.of("reservations", "admission_redemptions", "idempotency_records", "booking_events"))
        assertEquals(1, sql.queryForObject("SELECT count(*) FROM " + table, Integer.class));
    } finally {
      sql.update(
          "UPDATE workspace_memberships SET active=true WHERE workspace_id=? AND user_id=?",
          HARBOR,
          DemoSeed.id("alex"));
      issuer.restart();
    }
  }

  @org.junit.jupiter.api.io.TempDir static java.nio.file.Path material;
  private static TestIssuer issuer;

  @BeforeAll
  static void start() throws Exception {
    POSTGRES.start();
    String jdbc = POSTGRES.getJdbcUrl() + "&currentSchema=slotkeeper";
    owner = FixtureOwners.open(jdbc, POSTGRES.getUsername(), POSTGRES.getPassword());
    new JdbcTemplate(owner)
        .execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD 'local-http-test-only'");
    new JdbcTemplate(owner)
        .execute("CREATE ROLE slotkeeper_issuer LOGIN PASSWORD 'local-http-issuer-only'");
    Flyway.configure()
        .dataSource(owner)
        .defaultSchema("slotkeeper")
        .schemas("slotkeeper")
        .load()
        .migrate();
    sql = new JdbcTemplate(owner);
    DemoSeed.populate(owner);
    issuer = TestIssuer.start(material, jdbc);
    first = context(jdbc, "receiver1");
    second = context(jdbc, "receiver2");
    // Functional stress starts with established real mTLS connections; cold-start SLOs belong
    // to performance evidence. This consumes no booking approval and changes no product limit.
    for (var receiver : List.of(first, second)) {
      var transport = receiver.getBean(HttpClient.class);
      var warm =
          transport.send(
              HttpRequest.newBuilder(URI.create("https://localhost:" + issuer.port + "/health"))
                  .timeout(Duration.ofSeconds(5))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.discarding());
      assertEquals(
          200, warm.statusCode(), "The real pinned service transport must warm successfully.");
    }
    origin = "http://127.0.0.1:" + ((WebServerApplicationContext) first).getWebServer().getPort();
    otherOrigin =
        "http://127.0.0.1:" + ((WebServerApplicationContext) second).getWebServer().getPort();
    // The production logger admits only bounded types/codes, so a failed outage
    // assertion can retain its cause classification without exposing SQL text.
    FAILURE_TYPES.start();
    ((Logger) LoggerFactory.getLogger(ApiProblems.class)).addAppender(FAILURE_TYPES);
  }

  private static ConfigurableApplicationContext context(
      String jdbc, String identity, String... extra) {
    var arguments =
        new java.util.ArrayList<String>(java.util.List.of(issuer.receiverArguments(identity)));
    arguments.addAll(
        java.util.List.of(
            "--server.port=0",
            "--server.address=127.0.0.1",
            "--spring.datasource.url=" + jdbc,
            "--spring.datasource.username=slotkeeper_app",
            "--spring.datasource.password=local-http-test-only",
            "--slotkeeper.maintenance-enabled=false"));
    arguments.addAll(List.of(extra));
    return new SpringApplicationBuilder(SlotkeeperApplication.class)
        .run(arguments.toArray(String[]::new));
  }

  @AfterAll
  static void stop() throws Exception {
    ((Logger) LoggerFactory.getLogger(ApiProblems.class)).detachAppender(FAILURE_TYPES);
    FAILURE_TYPES.stop();
    if (first != null) first.close();
    if (second != null) second.close();
    if (issuer != null) issuer.close();
    if (owner != null) owner.close();
    POSTGRES.stop();
    if (issuer != null) issuer.removeTemporaryLog();
  }

  @BeforeEach
  void reset() {
    sql.execute(
        "TRUNCATE booking_events,idempotency_records,reservations,slots,rate_buckets,spring_session,admission_grants,admission_guards,admission_redemptions CASCADE");
    DemoSeed.provisionSlots(sql);
    browser = new Browser();
  }

  private static org.testcontainers.kafka.KafkaContainer alertBroker() {
    return new org.testcontainers.kafka.KafkaContainer(
            DockerImageName.parse(
                    "apache/kafka:4.2.0@sha256:9516fb7634bad307d17c33b589fde9023003b0cb761374f500002b980a3149b9")
                .asCompatibleSubstituteFor("apache/kafka"))
        .withCreateContainerCmdModifier(
            command ->
                command
                    .getHostConfig()
                    .withPortBindings(
                        new com.github.dockerjava.api.model.PortBinding(
                            com.github.dockerjava.api.model.Ports.Binding.bindIpAndPort(
                                "127.0.0.1", 0),
                            new com.github.dockerjava.api.model.ExposedPort(9092))));
  }

  private static ConfigurableApplicationContext alertReceiver(String bootstrap) {
    return context(
        POSTGRES.getJdbcUrl() + "&currentSchema=slotkeeper",
        "receiver1",
        "--slotkeeper.alerts.bootstrap=" + bootstrap);
  }

  @Test
  void kafkaRetriesTheSameRecordWhenTheInboxWriteRollsBack() throws Exception {
    try (var broker = alertBroker()) {
      broker.start();
      try (var receiver = alertReceiver(broker.getBootstrapServers())) {
        var metrics = receiver.getBean(io.micrometer.core.instrument.MeterRegistry.class);
        String target =
            "http://127.0.0.1:" + ((WebServerApplicationContext) receiver).getWebServer().getPort();
        String path = "/api/workspaces/" + HARBOR;
        String inbox = path + "/slot-alerts";
        var watcher = new Browser();
        watcher.login(origin, "morgan");
        browser.login(origin, "alex");
        var hold = browser.post(origin, path + "/holds", holdBody(0), "alert-recovery", true);
        assertEquals(201, hold.statusCode(), hold.body());
        String id = JSON.readTree(hold.body()).required("id").asString();
        assertEquals(200, watcher.post(target, inbox, holdBody(0), null, true).statusCode());

        // Only this disposable PostgreSQL fixture rejects the last step of inbox delivery.
        // The cancellation and the publication must still succeed.
        sql.execute(
            "ALTER TABLE slot_alerts ADD CONSTRAINT block_delivery CHECK (released_at IS NULL)");
        try {
          assertEquals(
              200,
              browser
                  .post(otherOrigin, path + "/reservations/" + id + "/cancel", "{}", null, true)
                  .statusCode());
          AlertReplayProbe.assertNoProgressAfterWriteFailure(broker.getBootstrapServers(), metrics);
          assertEquals(
              1, sql.queryForObject("SELECT count(*) FROM slot_alert_outbox", Integer.class));
          assertEquals("PENDING", alertState(watcher, target, inbox));
        } finally {
          sql.execute("ALTER TABLE slot_alerts DROP CONSTRAINT block_delivery");
        }

        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!"OPEN".equals(alertState(watcher, target, inbox))) {
          assertTrue(System.nanoTime() < deadline, "The original release was not retried");
          Thread.sleep(250);
        }
        AlertReplayProbe.assertSingleCommitAfterRecovery(broker.getBootstrapServers());
        assertEquals(1, metrics.counter("slotkeeper.alerts.published").count());
        assertEquals(1, metrics.counter("slotkeeper.alerts.delivered").count());
        assertEquals(
            0, sql.queryForObject("SELECT count(*) FROM slot_alert_outbox", Integer.class));
      }
    }
  }

  private static String alertState(Browser watcher, String target, String path) throws Exception {
    var response = watcher.get(target, path);
    assertEquals(200, response.statusCode());
    var items = JSON.readTree(response.body()).required("items");
    assertEquals(1, items.size());
    return items.get(0).required("state").asString();
  }

  @Test
  void kafkaDeliversWatchedReleasesAcrossReceiversWithoutExposingOwners() throws Exception {
    try (var broker = alertBroker()) {
      broker.start();
      try (var enabled = alertReceiver(broker.getBootstrapServers())) {
        String target =
            "http://127.0.0.1:" + ((WebServerApplicationContext) enabled).getWebServer().getPort();
        String path = "/api/workspaces/" + HARBOR;
        String inbox = path + "/slot-alerts";
        var watcher = new Browser();
        watcher.login(origin, "morgan");
        browser.login(origin, "alex");
        assertEquals(409, watcher.post(target, inbox, holdBody(0), null, true).statusCode());
        var hold = browser.post(origin, path + "/holds", holdBody(0), "alert-cross-receiver", true);
        assertEquals(201, hold.statusCode(), hold.body());
        String id = JSON.readTree(hold.body()).required("id").asString();
        var date =
            Instant.parse(JSON.readTree(hold.body()).required("startAt").asString())
                .atZone(ZoneId.of("Europe/Budapest"))
                .toLocalDate();
        String availability = path + "/availability?roomId=" + OAK + "&date=" + date;
        var guestSlot =
            JSON.readTree(watcher.get(target, availability).body()).required("slots").get(2);
        var ownSlot =
            JSON.readTree(browser.get(target, availability).body()).required("slots").get(2);
        assertTrue(guestSlot.required("watchable").asBoolean());
        assertFalse(ownSlot.required("watchable").asBoolean());
        assertFalse(guestSlot.has("ownerId"));
        assertEquals(409, browser.post(target, inbox, holdBody(0), null, true).statusCode());
        assertEquals(403, watcher.post(target, inbox, holdBody(0), null, false).statusCode());
        assertEquals(
            400,
            watcher
                .post(target, inbox, holdBody(0).replace("{", "{\"ownerId\":\"alex\","), null, true)
                .statusCode());
        var watch = watcher.post(target, inbox, holdBody(0), null, true);
        assertEquals(200, watch.statusCode(), watch.body());
        String watchId = JSON.readTree(watch.body()).required("id").asString();
        String dismiss = inbox + "/" + watchId + "/dismiss";
        assertEquals(404, browser.post(target, dismiss, "{}", null, true).statusCode());
        assertEquals(
            "WATCHING",
            JSON.readTree(watcher.get(target, inbox).body())
                .required("items")
                .get(0)
                .required("state")
                .asString());
        assertEquals(
            200,
            browser
                .post(otherOrigin, path + "/reservations/" + id + "/cancel", "{}", null, true)
                .statusCode());
        long limit = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (true) {
          var response = watcher.get(target, inbox);
          assertEquals(200, response.statusCode());
          var items = JSON.readTree(response.body()).required("items");
          assertEquals(1, items.size());
          assertFalse(response.body().contains(id));
          assertFalse(response.body().contains(DemoSeed.id("alex").toString()));
          if ("OPEN".equals(items.get(0).required("state").asString())) break;
          assertTrue(System.nanoTime() < limit, "The watched release did not arrive via Kafka");
          Thread.sleep(250);
        }
        assertEquals(
            0, sql.queryForObject("SELECT count(*) FROM slot_alert_outbox", Integer.class));
        var release =
            sql.queryForMap(
                """
            SELECT r.slot_id, e.id FROM reservations r JOIN booking_events e
            ON e.reservation_id=r.id AND e.workspace_id=r.workspace_id
            WHERE r.id=? AND e.kind='CANCELLED'
            """,
                UUID.fromString(id));
        AlertReplayProbe.verify(
            broker.getBootstrapServers(),
            enabled.getBean(io.micrometer.core.instrument.MeterRegistry.class),
            release.get("slot_id").toString(),
            release.get("id").toString());
        assertEquals(
            1,
            sql.queryForObject(
                "SELECT count(*) FROM slot_alerts WHERE released_at IS NOT NULL", Integer.class));
        assertEquals(204, watcher.post(target, dismiss, "{}", null, true).statusCode());
        assertTrue(JSON.readTree(watcher.get(target, inbox).body()).required("items").isEmpty());
      }
    }
  }

  @Test
  void withoutAnAlertBrokerTheFeatureIsHiddenAndWritesFailClosed() throws Exception {
    browser.login(origin, "alex");
    String path = "/api/workspaces/" + HARBOR + "/slot-alerts";
    var response = browser.get(origin, path);
    assertEquals(200, response.statusCode());
    var inbox = JSON.readTree(response.body());
    assertFalse(inbox.required("enabled").asBoolean());
    assertTrue(inbox.required("items").isEmpty());
    assertEquals(503, browser.post(origin, path, holdBody(0), null, true).statusCode());
    assertEquals(
        503,
        browser
            .post(origin, path + "/" + UUID.randomUUID() + "/dismiss", "{}", null, true)
            .statusCode());
    assertEquals(
        404, browser.get(origin, "/api/workspaces/" + STUDIO + "/slot-alerts").statusCode());
  }

  @Test
  void anonymousApiUses401AndLoginRotatesTheSession() throws Exception {
    assertEquals(401, browser.get(origin, "/api/workspaces").statusCode());
    browser.csrf(origin);
    String anonymousCookie = browser.sessionCookie();
    browser.login(origin, "alex");
    assertNotEquals(anonymousCookie, browser.sessionCookie());
    JsonNode view = JSON.readTree(browser.get(origin, "/api/session").body());
    assertTrue(view.path("authenticated").asBoolean());
    assertFalse(view.toString().contains("password"));
    HttpResponse<String> protectedView = browser.get(origin, "/api/workspaces");
    assertEquals(200, protectedView.statusCode());
    assertEquals(1, JSON.readTree(protectedView.body()).path("items").size());
    String cookie = browser.get(origin, "/api/csrf").headers().allValues("set-cookie").toString();
    assertFalse(protectedView.headers().firstValue("content-security-policy").orElse("").isBlank());
  }

  @Test
  void missingCsrfAndForeignWorkspaceCannotMutate() throws Exception {
    browser.login(origin, "alex");
    assertEquals(
        403,
        browser
            .post(origin, "/api/workspaces/" + HARBOR + "/holds", holdBody(0), null, false)
            .statusCode());
    assertEquals(404, browser.get(origin, "/api/workspaces/" + STUDIO + "/rooms").statusCode());
    assertEquals(0, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
  }

  @Test
  void scopedRoleNeverBecomesAGlobalAdmin() throws Exception {
    browser.login(origin, "jordan");
    assertEquals(
        403,
        browser
            .post(
                origin,
                "/api/workspaces/" + HARBOR + "/rooms",
                "{\"name\":\"Denied\",\"description\":\"\"}",
                null,
                true)
            .statusCode());
    assertEquals(
        201,
        browser
            .post(
                origin,
                "/api/workspaces/" + STUDIO + "/rooms",
                "{\"name\":\"Allowed\",\"description\":\"\"}",
                null,
                true)
            .statusCode());
  }

  @Test
  void unknownDuplicateOversizedAndWrongContentTypeInputsAreRejected() throws Exception {
    browser.login(origin, "alex");
    String path = "/api/workspaces/" + HARBOR + "/holds";
    assertEquals(
        400,
        browser
            .post(
                origin,
                path,
                holdBody(0).replace("}", ",\"ownerId\":\"" + DemoSeed.id("morgan") + "\"}"),
                "forged-owner-key",
                true)
            .statusCode());
    assertEquals(
        400,
        browser
            .post(
                origin,
                path,
                holdBody(0).replace("}", ",\"roomId\":\"" + OAK + "\"}"),
                "duplicate-key",
                true)
            .statusCode());
    assertEquals(
        413,
        browser
            .post(
                origin, path, "{\"padding\":\"" + "x".repeat(17000) + "\"}", "oversized-key", true)
            .statusCode());
    HttpRequest request =
        HttpRequest.newBuilder(URI.create(origin + path))
            .header("Content-Type", "text/plain")
            .header("X-CSRF-TOKEN", browser.token)
            .POST(HttpRequest.BodyPublishers.ofString(holdBody(0)))
            .build();
    assertEquals(
        415, browser.client.send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
    assertEquals(
        400,
        browser.get(origin, "/api/workspaces/" + HARBOR + "/my-bookings?size=999999").statusCode());
  }

  @Test
  void anotherOwnerCannotCancelAndRevocationDefeatsAReceiptReplay() throws Exception {
    browser.login(origin, "alex");
    String path = "/api/workspaces/" + HARBOR + "/holds";
    HttpResponse<String> created =
        browser.post(origin, path, holdBody(0), "protected-hold-key", true);
    assertEquals(201, created.statusCode(), created.body());
    String id = JSON.readTree(created.body()).path("id").asString();
    Browser other = new Browser();
    other.login(origin, "morgan");
    assertEquals(
        404,
        other
            .post(
                origin,
                "/api/workspaces/" + HARBOR + "/reservations/" + id + "/cancel",
                "{}",
                null,
                true)
            .statusCode());
    sql.update(
        "UPDATE workspace_memberships SET active=false WHERE workspace_id=? AND user_id=?",
        HARBOR,
        DemoSeed.id("alex"));
    try {
      assertEquals(
          404, browser.post(origin, path, holdBody(0), "protected-hold-key", true).statusCode());
    } finally {
      sql.update(
          "UPDATE workspace_memberships SET active=true WHERE workspace_id=? AND user_id=?",
          HARBOR,
          DemoSeed.id("alex"));
    }
  }

  @Test
  void sessionsAndLogoutAreSharedAcrossTwoActualAppInstances() throws Exception {
    browser.login(origin, "alex");
    assertEquals(200, browser.get(otherOrigin, "/api/workspaces").statusCode());
    assertEquals(204, browser.post(otherOrigin, "/api/logout", "{}", null, true).statusCode());
    assertEquals(401, browser.get(origin, "/api/workspaces").statusCode());
  }

  @Test
  void atomicLimitsIgnoreForgedForwardingHeaders() throws Exception {
    browser.login(origin, "alex");
    int rejected = 0;
    for (int i = 0; i < 125; i++) {
      HttpRequest request =
          HttpRequest.newBuilder(
                  URI.create(
                      (i % 2 == 0 ? origin : otherOrigin) + "/api/workspaces/" + HARBOR + "/holds"))
              .header("Content-Type", "application/json")
              .header("X-CSRF-TOKEN", browser.token)
              .header("Idempotency-Key", "limit-key-" + i)
              .header("X-Forwarded-For", "192.0.2." + (i % 250 + 1))
              .POST(HttpRequest.BodyPublishers.ofString(holdBody(0)))
              .build();
      HttpResponse<String> response =
          browser.client.send(request, HttpResponse.BodyHandlers.ofString());
      assertTrue(
          Set.of(201, 409, 429).contains(response.statusCode()),
          response.body()
              + "; index="
              + i
              + "; grants="
              + sql.queryForObject("SELECT count(*) FROM admission_grants", Integer.class)
              + "; categories="
              + io.github.gbalazsfalvi.slotkeeper.admission.IssuerClient.observedFailures());
      if (response.statusCode() == 429) {
        rejected++;
        assertTrue(Integer.parseInt(response.headers().firstValue("Retry-After").orElse("0")) >= 1);
      }
    }
    assertTrue(rejected > 0);
    assertEquals(1, sql.queryForObject("SELECT count(*) FROM reservations", Integer.class));
  }

  @Test
  void scopedMutationAdmissionBorrowsOnceAndRecordsOnlyAnAuthorizedAttempt() {
    var borrows = new AtomicInteger();
    var runtime =
        new DelegatingDataSource(first.getBean(DataSource.class)) {
          @Override
          public Connection getConnection() throws SQLException {
            borrows.incrementAndGet();
            return super.getConnection();
          }
        };
    var rates = new JdbcRateLimiter(new JdbcTemplate(runtime));
    UUID actor = DemoSeed.id("alex");
    assertEquals(0, rates.mutationRetryAfter(actor, HARBOR));
    int authorizedBorrows = borrows.getAndSet(0);
    assertEquals(
        ProblemCode.NOT_FOUND,
        assertThrows(RuleViolation.class, () -> rates.mutationRetryAfter(actor, STUDIO)).code());
    assertEquals(1, borrows.get());
    assertEquals(
        List.of(Map.of("scope_id", actor + ":" + HARBOR, "attempts", 1)),
        sql.queryForList("SELECT scope_id, attempts FROM rate_buckets WHERE kind='MUTATION'"));
    assertEquals(1, authorizedBorrows, "A scoped mutation should borrow one real connection.");
  }

  @Test
  void foreignWorkspaceProbesDoNotAllocateMutationBuckets() throws Exception {
    browser.login(origin, "alex");
    assertEquals(
        404,
        browser
            .post(
                origin,
                "/api/workspaces/" + STUDIO + "/holds",
                holdBody(0),
                "foreign-bucket-key",
                true)
            .statusCode());
    assertEquals(
        0,
        sql.queryForObject(
            "SELECT count(*) FROM rate_buckets WHERE kind='MUTATION'", Integer.class));
  }

  @Test
  void loginAndAnonymousTokenLimitsUseActualPeerAcrossBothInstances() throws Exception {
    browser.csrf(origin);
    int rejected = 0;
    for (int i = 0; i < 45; i++) {
      String target = i % 2 == 0 ? origin : otherOrigin;
      var request =
          HttpRequest.newBuilder(URI.create(target + "/api/session"))
              .header("Content-Type", "application/x-www-form-urlencoded")
              .header("X-CSRF-TOKEN", browser.token)
              .header("Forwarded", "for=192.0.2." + (i + 1))
              .POST(
                  HttpRequest.BodyPublishers.ofString(
                      "username=alex&password=incorrect-local-fixture"))
              .build();
      var response = browser.client.send(request, HttpResponse.BodyHandlers.ofString());
      assertTrue(Set.of(401, 429).contains(response.statusCode()), response.body());
      if (response.statusCode() == 429) rejected++;
    }
    assertTrue(rejected > 0);
    int anonymousRejected = 0;
    // An independent cookie jar is not necessary to trigger the peer admission boundary.
    for (int i = 0; i < 125; i++) {
      var response = browser.get(i % 2 == 0 ? origin : otherOrigin, "/api/csrf");
      assertTrue(Set.of(200, 429).contains(response.statusCode()));
      if (response.statusCode() == 429) anonymousRejected++;
    }
    assertTrue(anonymousRejected > 0);
  }

  @Test
  void adminClosureKeepsExistingBookingsButRejectsNewHolds() throws Exception {
    browser.login(origin, "morgan");
    String path = "/api/workspaces/" + HARBOR;
    var created =
        browser.post(
            origin,
            path + "/rooms",
            "{\"name\":\"HTTP closure check\",\"description\":\"Plain text\"}",
            null,
            true);
    assertEquals(201, created.statusCode());
    String roomId = JSON.readTree(created.body()).path("id").asString();
    var held =
        browser.post(
            origin,
            path + "/holds",
            holdBody(0).replace(OAK.toString(), roomId),
            "closed-room-hold",
            true);
    assertEquals(201, held.statusCode());
    String id = JSON.readTree(held.body()).path("id").asString();
    var patch =
        HttpRequest.newBuilder(URI.create(origin + path + "/rooms/" + roomId))
            .header("Content-Type", "application/json")
            .header("X-CSRF-TOKEN", browser.token)
            .method("PATCH", HttpRequest.BodyPublishers.ofString("{\"enabled\":false}"))
            .build();
    assertEquals(
        200, browser.client.send(patch, HttpResponse.BodyHandlers.ofString()).statusCode());
    assertEquals(
        200,
        browser
            .post(
                origin,
                path + "/reservations/" + id + "/confirm",
                "{}",
                "closed-room-confirm",
                true)
            .statusCode());
    assertEquals(
        409,
        browser
            .post(
                origin,
                path + "/holds",
                holdBody(1).replace(OAK.toString(), roomId),
                "closed-room-new-hold",
                true)
            .statusCode());
    assertTrue(browser.get(origin, path + "/activity").body().contains("CONFIRMED"));
  }

  @Test
  @Order(Integer.MAX_VALUE)
  void anUnavailableDatabaseProducesABounded503InsteadOfLeakingInternals() throws Exception {
    browser.login(origin, "alex");
    FAILURE_TYPES.list.clear();
    POSTGRES.stop();
    var response = browser.get(origin, "/api/workspaces");
    String diagnostic =
        FAILURE_TYPES.list.stream()
            .limit(8)
            .map(ILoggingEvent::getFormattedMessage)
            .collect(java.util.stream.Collectors.joining("; "));
    assertEquals(503, response.statusCode(), response.body() + "; safe diagnostics=" + diagnostic);
    assertFalse(response.body().contains("jdbc:"));
    assertFalse(response.body().contains("SELECT"));
    assertFalse(response.body().contains("password"));
  }

  private static String holdBody(int offset) {
    return "{\"roomId\":\""
        + OAK
        + "\",\"startAt\":\""
        + LocalDate.now(ZoneId.of("Europe/Budapest"))
            .plusDays(1)
            .atTime(10, 0)
            .plusMinutes(offset * 30L)
            .atZone(ZoneId.of("Europe/Budapest"))
            .toInstant()
        + "\"}";
  }

  private static final class Browser {
    final CookieManager cookies = new CookieManager(null, CookiePolicy.ACCEPT_ALL);
    final HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(cookies)
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    String token;

    HttpResponse<String> get(String target, String path) throws Exception {
      return client.send(
          HttpRequest.newBuilder(URI.create(target + path))
              .timeout(Duration.ofSeconds(10))
              .GET()
              .build(),
          HttpResponse.BodyHandlers.ofString());
    }

    void csrf(String target) throws Exception {
      token = JSON.readTree(get(target, "/api/csrf").body()).path("token").asString();
      assertFalse(token.isBlank());
    }

    void login(String target, String username) throws Exception {
      csrf(target);
      var request =
          HttpRequest.newBuilder(URI.create(target + "/api/session"))
              .header("Content-Type", "application/x-www-form-urlencoded")
              .header("X-CSRF-TOKEN", token)
              .POST(
                  HttpRequest.BodyPublishers.ofString(
                      "username="
                          + username
                          + "&password="
                          + URLEncoder.encode("Slotkeeper-Local-Only!", StandardCharsets.UTF_8)))
              .build();
      var response = client.send(request, HttpResponse.BodyHandlers.ofString());
      assertEquals(200, response.statusCode(), response.body());
      csrf(target);
    }

    String sessionCookie() {
      return cookies.getCookieStore().getCookies().stream()
          .filter(c -> c.getName().equals("SLOTKEEPER_SESSION"))
          .map(HttpCookie::getValue)
          .findFirst()
          .orElse("");
    }

    HttpResponse<String> post(String target, String path, String body, String key, boolean csrf)
        throws Exception {
      var request =
          HttpRequest.newBuilder(URI.create(target + path))
              .timeout(Duration.ofSeconds(15))
              .header("Content-Type", "application/json");
      if (csrf) request.header("X-CSRF-TOKEN", token);
      if (key != null) request.header("Idempotency-Key", key);
      return client.send(
          request.POST(HttpRequest.BodyPublishers.ofString(body)).build(),
          HttpResponse.BodyHandlers.ofString());
    }
  }
}
