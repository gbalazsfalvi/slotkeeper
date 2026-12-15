package io.github.gbalazsfalvi.slotkeeper.persistence;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.alert.SlotAlertPolicy;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import io.github.gbalazsfalvi.slotkeeper.core.workspace.Membership;
import java.time.Instant;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Private watches share the booking lock order, never the issuer's approval budget. */
@Component
public final class SlotAlertStore {
  private final JdbcTemplate sql;
  private final JdbcBookingUnitOfWork unit;

  /**
   * Shares the existing decision clock and transaction boundaries.
   *
   * @param source application database
   * @param clock independent booking clock
   */
  public SlotAlertStore(DataSource source, DatabaseTime clock) {
    sql = new JdbcTemplate(source);
    unit = new JdbcBookingUnitOfWork(source, clock);
  }

  /**
   * Safe projection. No reservation, holder or subscriber identity leaves the server.
   *
   * @param id private subscription identity
   * @param roomId scoped room
   * @param roomName current room name
   * @param startAt inclusive start
   * @param endAt exclusive end
   * @param state current actionable state
   * @param releasedAt original release time once delivered, otherwise null
   */
  public record Item(
      UUID id,
      UUID roomId,
      String roomName,
      Instant startAt,
      Instant endAt,
      SlotAlertPolicy.State state,
      Instant releasedAt) {}

  /**
   * Reads future subscriptions, projecting current availability even after delivery.
   *
   * @param actor signed-in owner
   * @param workspace selected workspace
   * @return bounded inbox ordered by start time
   */
  public List<Item> inbox(Actor actor, UUID workspace) {
    return unit.execute(
        tx -> {
          requireMember(tx, actor, workspace);
          var now = JdbcRows.timestamp(tx.now());
          return sql.query(
              """
          SELECT a.id, s.room_id, r.name, s.start_at, s.end_at, a.released_at,
                 CASE WHEN NOT r.enabled THEN 'DISABLED'
                      WHEN b.id IS NULL OR b.status IN ('EXPIRED','CANCELLED')
                           OR (b.status='HELD' AND b.expires_at<=?) THEN 'FREE'
                      WHEN b.id=a.reservation_id THEN 'ORIGINAL'
                      ELSE 'REPLACED' END AS occupancy
          FROM slot_alerts a
          JOIN slots s ON s.id=a.slot_id AND s.workspace_id=a.workspace_id
          JOIN rooms r ON r.id=s.room_id AND r.workspace_id=s.workspace_id
          LEFT JOIN reservations b ON b.id=s.assigned_reservation_id AND b.workspace_id=s.workspace_id
          WHERE a.workspace_id=? AND a.user_id=? AND s.start_at>?
          ORDER BY s.start_at, a.id LIMIT ?
          """,
              (row, n) -> {
                var released = JdbcRows.instant(row, "released_at");
                var occupancy = SlotAlertPolicy.Occupancy.valueOf(row.getString("occupancy"));
                return new Item(
                    JdbcRows.uuid(row, "id"),
                    JdbcRows.uuid(row, "room_id"),
                    row.getString("name"),
                    JdbcRows.instant(row, "start_at"),
                    JdbcRows.instant(row, "end_at"),
                    SlotAlertPolicy.state(released != null, occupancy),
                    released);
              },
              now,
              workspace,
              actor.userId(),
              now,
              SlotAlertPolicy.LIMIT);
        });
  }

  /**
   * Registers once per actor and slot. The lock prevents a gap between inspection and release.
   *
   * @param actor authenticated subscriber
   * @param workspace selected workspace
   * @param room selected room
   * @param start exact slot
   * @return stable subscription identity for this assignment
   */
  public UUID watch(Actor actor, UUID workspace, UUID room, Instant start) {
    return unit.execute(
        tx -> {
          var membership = requireMember(tx, actor, workspace);
          BookingPolicy.defaults().requireSlot(start, tx.now(), membership.timeZone());
          tx.lockActor(workspace, actor.userId());
          var slot = tx.lockSlot(workspace, room, start);
          var now = tx.now();
          requireMember(tx, actor, workspace);
          UUID target = SlotAlertPolicy.requireTarget(actor, slot, now);
          // A retry or a re-arm replaces no additional slot in the bounded inbox.
          int others =
              sql.queryForObject(
                  """
          SELECT count(*) FROM slot_alerts a
          JOIN slots s ON a.slot_id=s.id AND s.workspace_id=a.workspace_id
          WHERE a.workspace_id=? AND a.user_id=? AND a.slot_id<>? AND s.start_at>?
          """,
                  Integer.class,
                  workspace,
                  actor.userId(),
                  slot.id(),
                  JdbcRows.timestamp(now));
          if (others >= SlotAlertPolicy.LIMIT) throw new RuleViolation(ProblemCode.QUOTA_EXCEEDED);
          return sql.queryForObject(
              """
          INSERT INTO slot_alerts AS a(id,workspace_id,user_id,slot_id,reservation_id)
          VALUES(?,?,?,?,?)
          ON CONFLICT(workspace_id,user_id,slot_id) DO UPDATE SET
            id=CASE WHEN a.reservation_id=excluded.reservation_id THEN a.id ELSE excluded.id END,
            reservation_id=excluded.reservation_id, released_at=NULL
          RETURNING id
          """,
              UUID.class,
              UUID.randomUUID(),
              workspace,
              actor.userId(),
              slot.id(),
              target);
        });
  }

  /**
   * Removes exactly one watch. A stale dismissal cannot delete a subsequent re-arm.
   *
   * @param actor authenticated owner
   * @param workspace selected workspace
   * @param id watch identity
   */
  public void dismiss(Actor actor, UUID workspace, UUID id) {
    unit.execute(
        tx -> {
          requireMember(tx, actor, workspace);
          if (sql.update(
                  "DELETE FROM slot_alerts WHERE workspace_id=? AND user_id=? AND id=?",
                  workspace,
                  actor.userId(),
                  id)
              != 1) throw new RuleViolation(ProblemCode.NOT_FOUND);
          return true;
        });
  }

  private static Membership requireMember(BookingTransaction tx, Actor actor, UUID workspace) {
    return tx.membership(workspace, actor.userId())
        .orElseThrow(() -> new RuleViolation(ProblemCode.NOT_FOUND));
  }
}
