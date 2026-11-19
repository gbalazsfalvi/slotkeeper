package io.github.gbalazsfalvi.slotkeeper.issuer;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Actual PostgreSQL serializes issuance and persists debits before any signer can fail. */
class JdbcGrantLedgerTest {
  @Test
  void concurrentRenewalAndSigningFailureKeepOneNonceAndOneCharge() throws Exception {
    var original = grant("renewal-signing-race");
    advance(31);
    var primitive = new io.github.gbalazsfalvi.slotkeeper.permit.MlDsa65Signatures();
    var keys = primitive.generateKeyPair();
    var codec =
        new io.github.gbalazsfalvi.slotkeeper.permit.PermitCodec(
            primitive, "urn:slotkeeper:issuer:test", "urn:slotkeeper:booking:test");
    var failing =
        new io.github.gbalazsfalvi.slotkeeper.permit.PermitSignatures() {
          @Override
          public String algorithm() {
            return "ML-DSA-65";
          }

          @Override
          public int signatureBytes() {
            return 3309;
          }

          @Override
          public byte[] sign(byte[] message, java.security.PrivateKey key)
              throws java.security.GeneralSecurityException {
            throw new java.security.SignatureException("Synthetic fixed signer failure.");
          }

          @Override
          public boolean verify(byte[] message, byte[] value, java.security.PublicKey key)
              throws java.security.GeneralSecurityException {
            return primitive.verify(message, value, key);
          }
        };
    var broken =
        new GrantIssuer(
            ledger,
            new io.github.gbalazsfalvi.slotkeeper.permit.PermitCodec(
                failing, "urn:slotkeeper:issuer:test", "urn:slotkeeper:booking:test"),
            "test-key",
            keys.getPrivate(),
            new io.github.gbalazsfalvi.slotkeeper.permit.WorkspaceCapacity(
                Set.of(workspace, UUID.randomUUID())));
    var healthy =
        new GrantIssuer(
            ledger,
            codec,
            "test-key",
            keys.getPrivate(),
            new io.github.gbalazsfalvi.slotkeeper.permit.WorkspaceCapacity(
                Set.of(workspace, UUID.randomUUID())));
    try (var pool = Executors.newFixedThreadPool(2)) {
      var barrier = new CyclicBarrier(2);
      var failed =
          pool.submit(
              () -> {
                barrier.await();
                return assertThrows(
                        RuleViolation.class,
                        () -> broken.issue(new GrantRequest(intent("renewal-signing-race"), true)))
                    .code();
              });
      var recovered =
          pool.submit(
              () -> {
                barrier.await();
                return healthy.issue(new GrantRequest(intent("renewal-signing-race"), true));
              });
      assertEquals(ProblemCode.SERVICE_UNAVAILABLE, failed.get(8, TimeUnit.SECONDS));
      var verified =
          codec.verify(
              recovered.get(8, TimeUnit.SECONDS),
              intent("renewal-signing-race"),
              Map.of("test-key", keys.getPublic()));
      assertEquals(original.nonce(), verified.nonce());
      assertTrue(verified.issuedAt() >= original.expiresAt());
      assertEquals(1, admin.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
      assertEquals(
          1, admin.queryForObject("SELECT renewal_count FROM admission_grants", Integer.class));
    }
  }

  @Test
  void retentionPreservesTheRenewalWindowAndPurgesOldChargesThroughABoundedCapability() {
    grant("retention-intent");
    advance(599);
    var restricted = new JdbcTemplate(issuer);
    assertEquals(
        0, restricted.queryForObject("SELECT slotkeeper.purge_admission_grants()", Integer.class));
    var renewed = grant("retention-intent");
    assertTrue(renewed.expiresAt() - renewed.issuedAt() <= 1);
    advance(86400);
    restricted.queryForObject(
        "SELECT slotkeeper.observe_admission_time()", java.sql.Timestamp.class);
    assertEquals(
        1, restricted.queryForObject("SELECT slotkeeper.purge_admission_grants()", Integer.class));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> restricted.update("DELETE FROM admission_grants"));
  }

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
  static DriverManagerDataSource owner, issuer;
  static JdbcTemplate admin;
  JdbcGrantLedger ledger;
  final UUID actor = UUID.randomUUID(), workspace = UUID.randomUUID(), room = UUID.randomUUID();

  @BeforeAll
  static void database() {
    DB.start();
    owner =
        new DriverManagerDataSource(
            DB.getJdbcUrl() + "&currentSchema=slotkeeper", DB.getUsername(), DB.getPassword());
    admin = new JdbcTemplate(owner);
    admin.execute("CREATE ROLE slotkeeper_app LOGIN PASSWORD 'fixture-only'");
    admin.execute("CREATE ROLE slotkeeper_issuer LOGIN PASSWORD 'fixture-only'");
    Flyway.configure()
        .dataSource(owner)
        .defaultSchema("slotkeeper")
        .schemas("slotkeeper")
        .load()
        .migrate();
    issuer =
        new DriverManagerDataSource(
            DB.getJdbcUrl() + "&currentSchema=slotkeeper", "slotkeeper_issuer", "fixture-only");
  }

  @AfterAll
  static void stop() {
    DB.stop();
  }

  @BeforeEach
  void fixture() {
    admin.execute("TRUNCATE admission_grants,admission_guards,admission_redemptions");
    admin.update(
        "UPDATE decision_clock SET last_observed=greatest(last_observed,clock_timestamp())");
    ledger = new JdbcGrantLedger(issuer, "urn:slotkeeper:issuer:test", ApprovalBudget.standard());
  }

  HoldIntent intent(String key) {
    return HoldIntent.of(
        new Actor(actor), workspace, room, Instant.parse("2026-11-20T10:00:00Z"), key);
  }

  HoldPermit grant(String key) {
    return ledger.reserve(new GrantRequest(intent(key), true), "test-key");
  }

  void advance(long seconds) {
    admin.update(
        "UPDATE decision_clock SET last_observed=last_observed+(? * interval '1 second')", seconds);
  }

  @Test
  void threeDistinctIntentsAndLiveRecoveryDoNotRefundOrDoubleCharge() {
    HoldPermit first = grant("request-one");
    assertEquals(first, grant("request-one"));
    grant("request-two");
    grant("request-three");
    var denied = assertThrows(ApprovalLimit.class, () -> grant("request-four"));
    assertTrue(denied.retryAfter() > 0 && denied.retryAfter() <= 600);
    assertEquals(3, admin.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
    advance(600);
    assertNotNull(grant("request-four"));
  }

  @Test
  void renewalKeepsItsNonceChargeAndBindingAndOccursAtMostOnce() {
    HoldPermit first = grant("renew-request");
    advance(30);
    HoldPermit renewed = grant("renew-request");
    assertEquals(first.nonce(), renewed.nonce());
    assertTrue(renewed.issuedAt() >= first.expiresAt());
    assertEquals(
        1, admin.queryForObject("SELECT renewal_count FROM admission_grants", Integer.class));
    assertEquals(1, admin.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
    advance(30);
    assertEquals(
        ProblemCode.ADMISSION_EXPIRED,
        assertThrows(RuleViolation.class, () -> grant("renew-request")).code());
    var changed =
        new HoldIntent(
            actor,
            workspace,
            UUID.randomUUID(),
            intent("renew-request").startAt(),
            intent("renew-request").keyDigest());
    assertEquals(
        ProblemCode.IDEMPOTENCY_CONFLICT,
        assertThrows(
                RuleViolation.class,
                () -> ledger.reserve(new GrantRequest(changed, true), "test-key"))
            .code());
  }

  @Test
  void concurrentRecoveryHasOneChargeAndSigningFailureDoesNotUndoIt() throws Exception {
    try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
      var jobs = new ArrayList<Future<HoldPermit>>();
      for (int i = 0; i < 12; i++) jobs.add(pool.submit(() -> grant("race-request")));
      var nonce = jobs.getFirst().get().nonce();
      for (var job : jobs) assertEquals(nonce, job.get().nonce());
    }
    assertEquals(1, admin.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
    var primitive = new io.github.gbalazsfalvi.slotkeeper.permit.MlDsa65Signatures();
    var codec =
        new io.github.gbalazsfalvi.slotkeeper.permit.PermitCodec(
            primitive, "urn:slotkeeper:issuer:test", "urn:slotkeeper:booking:test");
    var wrongKey = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
    var signer =
        new GrantIssuer(
            ledger,
            codec,
            "test-key",
            wrongKey.getPrivate(),
            new io.github.gbalazsfalvi.slotkeeper.permit.WorkspaceCapacity(
                Set.of(workspace, UUID.randomUUID())));
    assertEquals(
        ProblemCode.SERVICE_UNAVAILABLE,
        assertThrows(
                RuleViolation.class,
                () -> signer.issue(new GrantRequest(intent("sign-failure"), true)))
            .code());
    assertEquals(2, admin.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
  }

  @Test
  void roleCanObserveClockButCannotReadOrWriteBookingOrClockTables() {
    var restricted = new JdbcTemplate(issuer);
    assertNotNull(
        restricted.queryForObject(
            "SELECT slotkeeper.observe_admission_time()", java.sql.Timestamp.class));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> restricted.queryForList("SELECT * FROM reservations"));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> restricted.update("UPDATE decision_clock SET last_observed=clock_timestamp()"));
    assertThrows(
        org.springframework.dao.DataAccessException.class,
        () -> restricted.update("DELETE FROM reservations"));
  }

  @Test
  void missingClockCapabilityFailsClosedWithoutCharging() {
    admin.execute("REVOKE EXECUTE ON FUNCTION observe_admission_time() FROM slotkeeper_issuer");
    try {
      assertEquals(
          ProblemCode.SERVICE_UNAVAILABLE,
          assertThrows(RuleViolation.class, () -> grant("unavailable-clock")).code());
      assertEquals(0, admin.queryForObject("SELECT count(*) FROM admission_grants", Integer.class));
    } finally {
      admin.execute("GRANT EXECUTE ON FUNCTION observe_admission_time() TO slotkeeper_issuer");
    }
  }
}
