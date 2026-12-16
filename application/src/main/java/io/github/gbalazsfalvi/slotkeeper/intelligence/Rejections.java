package io.github.gbalazsfalvi.slotkeeper.intelligence;

import io.github.gbalazsfalvi.slotkeeper.security.ApiProblems.Rejection;
import java.time.*;
import java.util.*;
import javax.sql.DataSource;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/** Intentionally lossy, bounded counters. No I/O on the rejection path. */
@Component
@ConditionalOnProperty(name = "slotkeeper.analytics.enabled", havingValue = "true")
final class Rejections {
  private record Bucket(Rejection key, long minute) {}

  private final Map<Bucket, Integer> counts = new LinkedHashMap<>();
  private final JdbcTemplate db;
  private long dropped;

  Rejections(DataSource source) {
    db = new JdbcTemplate(source);
  }

  @EventListener
  synchronized void count(Rejection key) {
    var b = new Bucket(key, Instant.now().getEpochSecond() / 60);
    if (counts.size() >= 2048 && !counts.containsKey(b) || counts.getOrDefault(b, 0) >= 60) {
      dropped++;
      return;
    }
    counts.merge(b, 1, Integer::sum);
  }

  synchronized long dropped() {
    return dropped;
  }

  void flush() {
    Map<Bucket, Integer> closed = new LinkedHashMap<>();
    synchronized (this) {
      long now = Instant.now().getEpochSecond() / 60;
      counts
          .entrySet()
          .removeIf(
              e -> {
                if (e.getKey().minute() >= now) return false;
                closed.put(e.getKey(), e.getValue());
                return true;
              });
    }
    closed.forEach(
        (b, total) -> {
          var k = b.key();
          try {
            db.update(
                """
 INSERT INTO analytics_events(workspace,member,kind,happened,amount)
 SELECT workspace_id,analytics_member_ref(workspace_id,user_id),?,to_timestamp(?),?
 FROM workspace_memberships m JOIN users u ON u.id=m.user_id
 WHERE workspace_id=? AND user_id=? AND active AND enabled
 ON CONFLICT(workspace,member,kind,happened) WHERE reservation IS NULL
 DO UPDATE SET amount=least(60,analytics_events.amount+excluded.amount),
 received=NULL, indexed=NULL,assessed=NULL,due=now()
 """,
                k.code().name(),
                b.minute() * 60,
                total,
                k.workspace(),
                k.actor());
          } catch (org.springframework.dao.DataAccessException unavailable) {
            synchronized (this) {
              dropped += total;
            }
          }
        });
  }
}
