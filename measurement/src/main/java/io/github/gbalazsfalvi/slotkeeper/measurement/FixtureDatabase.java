package io.github.gbalazsfalvi.slotkeeper.measurement;

import com.github.dockerjava.api.model.*;
import com.zaxxer.hikari.HikariDataSource;
import io.github.gbalazsfalvi.slotkeeper.persistence.*;
import io.github.gbalazsfalvi.slotkeeper.security.SessionPrincipal;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextImpl;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Fresh, loopback-only, quota-limited PostgreSQL fixture; owner capabilities never reach children.
 */
final class FixtureDatabase implements AutoCloseable {
  static final String APP_PASSWORD = "synthetic-measurement-app-only",
      ISSUER_PASSWORD = "synthetic-measurement-issuer-only";
  private final PostgreSQLContainer container;
  private final JdbcTemplate owner;
  private final HikariDataSource ownerConnections;
  private final ComparisonArm arm;
  private final Instant start;

  FixtureDatabase(ComparisonArm arm) {
    this.arm = arm;
    container =
        new PostgreSQLContainer(
                DockerImageName.parse(
                        "postgres:18.7@sha256:2ea8630df176ad090ec92136dee850397c5af8781e4bcf2e4162593691c61bbc")
                    .asCompatibleSubstituteFor("postgres"))
            .withLabel("io.slotkeeper.fixture", UUID.randomUUID().toString())
            .withCreateContainerCmdModifier(
                command ->
                    command
                        .getHostConfig()
                        .withNanoCPUs(2_000_000_000L)
                        .withMemory(512L * 1024 * 1024)
                        .withPortBindings(
                            new PortBinding(
                                Ports.Binding.bindIpAndPort("127.0.0.1", 0),
                                new ExposedPort(5432))));
    container.start();
    ownerConnections = new HikariDataSource();
    ownerConnections.setJdbcUrl(jdbc());
    ownerConnections.setUsername(container.getUsername());
    ownerConnections.setPassword(container.getPassword());
    ownerConnections.setMaximumPoolSize(2);
    ownerConnections.setMinimumIdle(1);
    ownerConnections.setConnectionTimeout(3000);
    ownerConnections.setValidationTimeout(1000);
    // Setup is outside measured arrivals, but still needs bounded reusable transport resources.
    // Per-statement new sockets can exhaust Windows endpoint reuse without stressing the product.
    var source = ownerConnections;
    owner = new JdbcTemplate(source);
    try {
      owner.execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD '" + APP_PASSWORD + "'");
      owner.execute("CREATE ROLE slotkeeper_issuer LOGIN PASSWORD '" + ISSUER_PASSWORD + "'");
      var flyway =
          Flyway.configure().dataSource(source).schemas("slotkeeper").defaultSchema("slotkeeper");
      if (!arm.signed()) flyway.target("2");
      flyway.load().migrate();
      DemoSeed.populate(source);
      start =
          LocalDate.now(ZoneId.of("Europe/Budapest"))
              .plusDays(1)
              .atTime(9, 0)
              .atZone(ZoneId.of("Europe/Budapest"))
              .toInstant();
    } catch (RuntimeException failure) {
      ownerConnections.close();
      container.stop();
      throw failure;
    }
  }

  String jdbc() {
    String url = container.getJdbcUrl();
    return url + (url.contains("?") ? "&" : "?") + "currentSchema=slotkeeper";
  }

  JdbcTemplate owner() {
    return owner;
  }

  Instant start() {
    return start;
  }

  void reset(int actorCount) {
    if (actorCount < 1 || actorCount > 100)
      throw new IllegalArgumentException("Invalid fixture population.");
    // Every caller first drains all owned requests. These owner-only resets are not product APIs.
    String admission =
        arm.signed() ? ",admission_redemptions,admission_grants,admission_guards" : "";
    owner.execute(
        "TRUNCATE booking_events,idempotency_records,actor_booking_guards,reservations,slots,rate_buckets,spring_session"
            + admission
            + " CASCADE");
    // A disposable dataset has no retained decisions. Recreate its clock only after requests
    // drain; a backward UPDATE of the live clock would correctly violate V002's trigger.
    owner.execute("TRUNCATE decision_clock");
    owner.update("INSERT INTO decision_clock(id,last_observed) VALUES(1,clock_timestamp())");
    for (int i = 0; i < actorCount; i++) {
      owner.update(
          "INSERT INTO users(id,username,display_name,password_hash) SELECT ?,?,?,password_hash FROM users WHERE username='alex' ON CONFLICT(id) DO NOTHING",
          subject(i),
          "measure-" + i,
          "Synthetic participant " + i);
      owner.update(
          "INSERT INTO workspace_memberships(workspace_id,user_id,role) VALUES(?,?,'MEMBER') ON CONFLICT DO NOTHING",
          workspace(i),
          subject(i));
    }
    for (String scope : List.of("harbor", "studio"))
      for (int room = 0; room < 7; room++) {
        UUID workspace = DemoSeed.id(scope), id = DemoSeed.id("measure-room-" + scope + "-" + room);
        owner.update(
            "INSERT INTO rooms(id,workspace_id,name,description) VALUES(?,?,?,'Synthetic measurement room') ON CONFLICT DO NOTHING",
            id,
            workspace,
            "Measurement room " + room);
        for (int index = 0; index < 16; index++) {
          var begins = start.plusSeconds(index * 1800L);
          owner.update(
              "INSERT INTO slots(id,workspace_id,room_id,start_at,end_at) VALUES(?,?,?,?,?) ON CONFLICT DO NOTHING",
              UUID.randomUUID(),
              workspace,
              id,
              java.sql.Timestamp.from(begins),
              java.sql.Timestamp.from(begins.plusSeconds(1800)));
        }
      }
  }

  WorkloadIntent intent(int actor, int ordinal, String key) {
    if (actor < 0 || actor >= 100 || ordinal < 0 || ordinal > 1)
      throw new IllegalArgumentException("Invalid fixture intent.");
    int index = (actor % 50) * 2 + ordinal;
    String scope = actor < 50 ? "harbor" : "studio";
    return new WorkloadIntent(
        actor,
        workspace(actor),
        DemoSeed.id("measure-room-" + scope + "-" + (index / 16)),
        start.plusSeconds((index % 16) * 1800L),
        key);
  }

  String session(int actor) throws IOException {
    String sessionId = UUID.randomUUID().toString(), primary = UUID.randomUUID().toString();
    long now = System.currentTimeMillis();
    var principal =
        new SessionPrincipal(
            subject(actor), "measure-" + actor, "Synthetic participant " + actor, null);
    var context =
        new SecurityContextImpl(
            UsernamePasswordAuthenticationToken.authenticated(
                principal, null, principal.getAuthorities()));
    byte[] bytes;
    try (var target = new ByteArrayOutputStream();
        var serialized = new ObjectOutputStream(target)) {
      serialized.writeObject(context);
      serialized.flush();
      bytes = target.toByteArray();
    }
    owner.update(
        "INSERT INTO spring_session(primary_id,session_id,creation_time,last_access_time,max_inactive_interval,expiry_time,principal_name) VALUES(?,?,?,?,?,?,?)",
        primary,
        sessionId,
        now,
        now,
        1800,
        now + 1_800_000,
        "measure-" + actor);
    owner.update(
        "INSERT INTO spring_session_attributes(session_primary_id,attribute_name,attribute_bytes) VALUES(?,'SPRING_SECURITY_CONTEXT',?)",
        primary,
        bytes);
    return "SLOTKEEPER_SESSION="
        + Base64.getEncoder().encodeToString(sessionId.getBytes(StandardCharsets.UTF_8));
  }

  Instant time() {
    try (var clock = new DatabaseTime(owner.getDataSource())) {
      return clock.now();
    }
  }

  void advanceTo(Instant value) {
    owner.update(
        "UPDATE decision_clock SET last_observed=greatest(last_observed,?::timestamptz) WHERE id=1",
        value.toString());
  }

  long activeHolds() {
    return owner.queryForObject(
        "SELECT count(*) FROM reservations WHERE status='HELD' AND expires_at>(SELECT last_observed FROM decision_clock WHERE id=1)",
        Long.class);
  }

  long charges(int actor) {
    return arm.signed()
        ? owner.queryForObject(
            "SELECT count(*) FROM admission_grants WHERE actor_id=?", Long.class, subject(actor))
        : 0;
  }

  long invariantViolations(ComparisonArm current) {
    long violations =
        owner.queryForObject(
            "SELECT count(*) FROM slots s LEFT JOIN reservations r ON r.id=s.assigned_reservation_id WHERE s.assigned_reservation_id IS NOT NULL AND (r.id IS NULL OR r.workspace_id<>s.workspace_id OR r.room_id<>s.room_id OR r.slot_id<>s.id)",
            Long.class);
    violations +=
        owner.queryForObject(
            "SELECT count(*) FROM reservations r WHERE NOT EXISTS(SELECT 1 FROM booking_events e WHERE e.reservation_id=r.id AND e.kind='HOLD_CREATED') OR NOT EXISTS(SELECT 1 FROM idempotency_records i WHERE i.reservation_id=r.id AND i.actor_id=r.owner_id AND i.workspace_id=r.workspace_id AND i.operation='CREATE_HOLD')",
            Long.class);
    violations +=
        owner.queryForObject(
            "SELECT count(*) FROM (SELECT owner_id,workspace_id FROM reservations WHERE status='HELD' AND expires_at>(SELECT last_observed FROM decision_clock WHERE id=1) GROUP BY owner_id,workspace_id HAVING count(*)>2) invalid",
            Long.class);
    violations +=
        owner.queryForObject(
            "SELECT count(*) FROM (SELECT workspace_id,actor_id,request_key FROM idempotency_records WHERE operation='CREATE_HOLD' GROUP BY workspace_id,actor_id,request_key HAVING count(DISTINCT reservation_id)>1) invalid",
            Long.class);
    if (current.signed()) {
      violations +=
          owner.queryForObject(
              "SELECT count(*) FROM reservations r WHERE NOT EXISTS(SELECT 1 FROM admission_redemptions d WHERE d.reservation_id=r.id AND d.actor_id=r.owner_id AND d.workspace_id=r.workspace_id)",
              Long.class);
      violations +=
          owner.queryForObject(
              "SELECT count(*) FROM admission_redemptions d JOIN reservations r ON r.id=d.reservation_id WHERE NOT EXISTS(SELECT 1 FROM admission_grants g WHERE g.nonce=d.nonce AND g.actor_id=d.actor_id AND g.workspace_id=d.workspace_id AND g.key_digest=d.key_digest AND g.room_id=r.room_id AND g.start_at::timestamptz=r.start_at)",
              Long.class);
    }
    return violations;
  }

  double occupiedMinutes(Instant begins, Instant ends) {
    return owner.queryForObject(
        "SELECT coalesce(sum(greatest(0,extract(epoch FROM least(expires_at,?::timestamptz)-greatest(created_at,?::timestamptz))))/60.0,0) FROM reservations WHERE status IN ('HELD','EXPIRED')",
        Double.class,
        ends.toString(),
        begins.toString());
  }

  static UUID subject(int actor) {
    return DemoSeed.id("measurement-subject-" + actor);
  }

  static UUID workspace(int actor) {
    return DemoSeed.id(actor < 50 ? "harbor" : "studio");
  }

  @Override
  public void close() {
    ownerConnections.close();
    container.stop();
  }
}
