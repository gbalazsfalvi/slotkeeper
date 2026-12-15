package io.github.gbalazsfalvi.slotkeeper.persistence;

import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Durable handoff between committed releases and the alert inbox. Publication and delivery each use
 * one atomic statement. No row lock or JDBC connection is held during a Kafka call.
 */
@Component
public final class ReleaseOutbox {
  private final JdbcTemplate sql;

  /**
   * Uses the restricted booking role.
   *
   * @param source receiver database
   */
  public ReleaseOutbox(DataSource source) {
    sql = new JdbcTemplate(source);
  }

  /**
   * Retires at most 200 expired watches and 200 obsolete signals, even during a broker outage.
   * Cleanup runs in separate short statements, outside of the booking and event transactions.
   *
   * @param now durable booking time, never Kafka event time
   * @return total rows retired
   */
  public int retirePast(java.time.Instant now) {
    var cutoff = JdbcRows.timestamp(now);
    int watches =
        sql.update(
            """
        DELETE FROM slot_alerts WHERE id IN (
          SELECT a.id FROM slot_alerts a JOIN slots s ON s.id=a.slot_id
          WHERE s.start_at<=? ORDER BY s.start_at,a.id
          LIMIT 200 FOR UPDATE OF a SKIP LOCKED)
        """,
            cutoff);
    int signals =
        sql.update(
            """
        DELETE FROM slot_alert_outbox WHERE event_id IN (
          SELECT q.event_id FROM slot_alert_outbox q JOIN booking_events e ON e.id=q.event_id
          JOIN reservations r ON r.id=e.reservation_id
          WHERE r.start_at<=? ORDER BY r.start_at,q.event_id
          LIMIT 200 FOR UPDATE OF q SKIP LOCKED)
        """,
            cutoff);
    return watches + signals;
  }

  /**
   * The only values permitted on the wire. Neither identifies a user.
   *
   * @param slotId stable partition key
   * @param eventId immutable booking event identity
   */
  public record Release(UUID slotId, UUID eventId) {}

  /**
   * Claims one due event. A producer crash, broker outage or lost consumer progress leaves the
   * event eligible again after thirty seconds. Transport time never changes booking time.
   *
   * @return a short-lived publication lease, if one is due
   */
  public Optional<Release> claim() {
    return sql
        .query(
            """
        WITH candidate AS (
          SELECT event_id FROM slot_alert_outbox WHERE next_attempt_at<=statement_timestamp()
          ORDER BY next_attempt_at,event_id LIMIT 1 FOR UPDATE SKIP LOCKED
        )
        UPDATE slot_alert_outbox q SET next_attempt_at=clock_timestamp()+interval '30 seconds'
        FROM candidate c JOIN booking_events e ON e.id=c.event_id
        JOIN reservations r ON r.workspace_id=e.workspace_id AND r.id=e.reservation_id
        WHERE q.event_id=c.event_id
        RETURNING r.slot_id, q.event_id
        """,
            (row, n) -> new Release(JdbcRows.uuid(row, "slot_id"), JdbcRows.uuid(row, "event_id")))
        .stream()
        .findFirst();
  }

  /**
   * Consumes only a matching outstanding release. Recipient selection comes entirely from the
   * database. Deleting the outbox entry and updating every eligible watcher commit together, making
   * redelivery after a lost offset commit harmless.
   *
   * @param slotId Kafka key
   * @param eventId event reference
   * @return number of newly delivered inbox items
   */
  public int deliver(UUID slotId, UUID eventId) {
    return sql.update(
        """
        WITH release AS (
          DELETE FROM slot_alert_outbox q USING booking_events e, reservations r
          WHERE q.event_id=? AND e.id=q.event_id AND e.kind IN ('CANCELLED','EXPIRED')
            AND e.workspace_id=r.workspace_id AND e.reservation_id=r.id AND r.slot_id=?
          RETURNING e.workspace_id,e.reservation_id,e.occurred_at
        ), audience AS (
          SELECT a.id, a.reservation_id, x.occurred_at, (m.active AND u.enabled) AS eligible
          FROM release x JOIN slot_alerts a ON a.workspace_id=x.workspace_id
            AND a.reservation_id=x.reservation_id AND a.released_at IS NULL
          JOIN workspace_memberships m ON m.workspace_id=a.workspace_id AND m.user_id=a.user_id
          JOIN users u ON u.id=a.user_id
        ), revoked AS (
          DELETE FROM slot_alerts a USING audience b
          WHERE a.id=b.id AND a.reservation_id=b.reservation_id AND NOT b.eligible
        )
        UPDATE slot_alerts a SET released_at=b.occurred_at FROM audience b
        WHERE a.id=b.id AND a.reservation_id=b.reservation_id AND b.eligible
        """,
        eventId,
        slotId);
  }
}
