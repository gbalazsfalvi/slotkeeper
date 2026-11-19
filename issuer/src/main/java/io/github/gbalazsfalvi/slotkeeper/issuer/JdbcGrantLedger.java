package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import java.security.SecureRandom;
import java.sql.*;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.JdbcTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Actor-scoped ledger locks prevent double debit without a workspace-wide long-window quota. */
public final class JdbcGrantLedger implements GrantLedger {
  private final DataSource source;
  private final JdbcTemplate sql;
  private final TransactionTemplate transactions;
  private final String issuer;
  private final ApprovalBudget budget;
  private final SecureRandom random = new SecureRandom();

  /**
   * Wires only issuer-role connections; the role cannot access reservation tables.
   *
   * @param source bounded issuer connection source
   * @param issuer pinned authority name
   * @param budget fixed composition-time policy
   */
  public JdbcGrantLedger(DataSource source, String issuer, ApprovalBudget budget) {
    this.source = source;
    this.issuer = issuer;
    this.budget = budget;
    sql = new JdbcTemplate(source);
    transactions = new TransactionTemplate(new JdbcTransactionManager(source));
    transactions.setTimeout(2);
  }

  @Override
  public HoldPermit reserve(GrantRequest request, String kid) {
    return Objects.requireNonNull(transactions.execute(status -> reserveLocked(request, kid)));
  }

  private HoldPermit reserveLocked(GrantRequest request, String kid) {
    HoldIntent intent = request.intent();
    sql.update(
        "INSERT INTO admission_guards(actor_id,workspace_id) VALUES(?,?) ON CONFLICT DO NOTHING",
        intent.actorId(),
        intent.workspaceId());
    sql.queryForObject(
        "SELECT actor_id FROM admission_guards WHERE actor_id=? AND workspace_id=? FOR UPDATE",
        UUID.class,
        intent.actorId(),
        intent.workspaceId());
    long now = observeTime();
    var previous =
        sql.query(
            "SELECT * FROM admission_grants WHERE actor_id=? AND workspace_id=? AND key_digest=? FOR UPDATE",
            (r, n) ->
                new Stored(
                    new HoldPermit(
                        issuer,
                        r.getString("key_id"),
                        r.getString("nonce"),
                        new HoldIntent(
                            intent.actorId(),
                            intent.workspaceId(),
                            r.getObject("room_id", UUID.class),
                            Instant.parse(r.getString("start_at")),
                            r.getString("key_digest")),
                        r.getLong("issued_at"),
                        r.getLong("expires_at")),
                    r.getLong("charged_at"),
                    r.getInt("renewal_count")),
            intent.actorId(),
            intent.workspaceId(),
            intent.keyDigest());
    if (!previous.isEmpty()) {
      Stored stored = previous.getFirst();
      if (!stored.permit.intent().equals(intent))
        throw new RuleViolation(ProblemCode.IDEMPOTENCY_CONFLICT);
      if (!stored.permit.keyId().equals(kid))
        throw new RuleViolation(ProblemCode.ADMISSION_REJECTED);
      if (now < stored.permit.expiresAt()) return stored.permit;
      if (!request.allowRenewal() || stored.renewals != 0 || now >= stored.chargedAt + 600)
        throw new RuleViolation(ProblemCode.ADMISSION_EXPIRED);
      long exp = Math.min(now + 30, stored.chargedAt + 600);
      sql.update(
          "UPDATE admission_grants SET issued_at=?,expires_at=?,renewal_count=1 WHERE actor_id=? AND workspace_id=? AND key_digest=?",
          now,
          exp,
          intent.actorId(),
          intent.workspaceId(),
          intent.keyDigest());
      return new HoldPermit(issuer, kid, stored.permit.nonce(), intent, now, exp);
    }
    var charges =
        sql.queryForList(
            "SELECT charged_at FROM admission_grants WHERE actor_id=? AND workspace_id=? AND charged_at>? ORDER BY charged_at",
            Long.class,
            intent.actorId(),
            intent.workspaceId(),
            now - 600);
    if (!budget.allows(charges.size()))
      throw new ApprovalLimit((int) Math.max(1, charges.getFirst() + 600 - now));
    byte[] bytes = new byte[16];
    random.nextBytes(bytes);
    String nonce = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    HoldPermit permit = new HoldPermit(issuer, kid, nonce, intent, now, now + 30);
    sql.update(
        "INSERT INTO admission_grants(actor_id,workspace_id,key_digest,room_id,start_at,nonce,key_id,charged_at,issued_at,expires_at,renewal_count) VALUES(?,?,?,?,?,?,?,?,?,?,0)",
        intent.actorId(),
        intent.workspaceId(),
        intent.keyDigest(),
        intent.roomId(),
        intent.startAt().toString(),
        nonce,
        kid,
        now,
        now,
        now + 30);
    return permit;
  }

  private long observeTime() {
    // A separate autocommit connection releases the singleton clock before signing/booking.
    // The configured pool reserves four slots for at most two active issuer jobs.
    try (Connection connection = source.getConnection();
        PreparedStatement statement =
            connection.prepareStatement("SELECT slotkeeper.observe_admission_time()")) {
      connection.setAutoCommit(true);
      statement.setQueryTimeout(1);
      try (ResultSet result = statement.executeQuery()) {
        if (!result.next()) throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
        return result.getObject(1, OffsetDateTime.class).toEpochSecond();
      }
    } catch (SQLException failure) {
      throw new RuleViolation(ProblemCode.SERVICE_UNAVAILABLE);
    }
  }

  private record Stored(HoldPermit permit, long chargedAt, int renewals) {}
}
