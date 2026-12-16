package io.github.gbalazsfalvi.slotkeeper.intelligence;

import io.github.gbalazsfalvi.slotkeeper.analytics.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;

/** Causal snapshots are immutable once opened. ML enrichment is an independent retryable step. */
final class Assessments {
  private final JdbcTemplate db;
  private final TransactionTemplate tx;
  private final Remote remote;

  private record Point(UUID id, UUID workspace, String member, long end) {}

  Assessments(JdbcTemplate db, TransactionTemplate tx, Remote remote) {
    this.db = db;
    this.tx = tx;
    this.remote = remote;
  }

  void update() {
    for (int i = 0; i < 32; i++) {
      Boolean found =
          tx.execute(
              status -> {
                var points =
                    db.query(
                        """
 SELECT id,workspace,member,floor(extract(epoch from happened))::bigint FROM analytics_events
 WHERE (CASE WHEN envelope IS NULL THEN received ELSE risk_received END) IS NOT NULL AND assessed IS NULL ORDER BY happened,id LIMIT 1 FOR UPDATE SKIP LOCKED
 """,
                        (r, n) ->
                            new Point(
                                r.getObject(1, UUID.class),
                                r.getObject(2, UUID.class),
                                r.getString(3),
                                r.getLong(4)));
                if (points.isEmpty()) return false;
                var p = points.getFirst();
                // Serialize each member, including late arrivals in other hours.
                db.queryForList(
                    "SELECT pg_advisory_xact_lock(hashtextextended(?, 912))",
                    p.workspace() + ":" + p.member());
                // Coalesce the pending member-hour while keeping the first
                // threshold crossing, even if its score falls before the hour ends.
                var batch =
                    db.query(
                        """
 SELECT id,floor(extract(epoch from happened))::bigint FROM analytics_events
 WHERE workspace=? AND member=? AND (CASE WHEN envelope IS NULL THEN received ELSE risk_received END) IS NOT NULL AND assessed IS NULL
 AND happened>=to_timestamp(?) AND happened<date_trunc('hour',to_timestamp(?),'UTC')+interval '1 hour'
 ORDER BY happened,id LIMIT 256 FOR UPDATE SKIP LOCKED
 """,
                        (r, n) ->
                            new Point(
                                r.getObject(1, UUID.class),
                                p.workspace(),
                                p.member(),
                                r.getLong(2)),
                        p.workspace(),
                        p.member(),
                        p.end(),
                        p.end());
                var times = batch.stream().map(Point::end).distinct().toList();
                var last = times.getLast();
                var history = history(p, last);
                for (long at : times) {
                  if (at == last || Behaviour.rules(Behaviour.window(history, at, 3600)) > 90) {
                    evaluate(p, at, history);
                    break;
                  }
                }
                var ends =
                    db.queryForList(
                        """
 SELECT DISTINCT floor(extract(epoch from observed))::bigint FROM analytics_assessments
 WHERE workspace=? AND member=? AND observed>to_timestamp(?) AND observed<to_timestamp(?)+interval '24 hours' AND state='OBSERVED'
 """,
                        Long.class,
                        p.workspace(),
                        p.member(),
                        last,
                        last);
                for (long end : ends) evaluate(p, end, history(p, end));
                db.batchUpdate(
                    "UPDATE analytics_events SET assessed=clock_timestamp() WHERE id=?",
                    batch.stream().map(row -> new Object[] {row.id()}).toList());
                return true;
              });
      if (!Boolean.TRUE.equals(found)) return;
    }
  }

  private List<Event> history(Point p, long end) {
    return db.query(
        """
 SELECT floor(extract(epoch from happened))::bigint,kind,reservation,room,slot,amount
 FROM analytics_events WHERE workspace=? AND member=? AND (CASE WHEN envelope IS NULL THEN received ELSE risk_received END) IS NOT NULL
 AND happened>=to_timestamp(?)-interval '24 hours' AND happened<to_timestamp(?)+interval '1 second'
 """,
        (r, n) ->
            new Event(
                r.getLong(1),
                r.getString(2),
                r.getString(3),
                r.getString(4),
                r.getString(5),
                r.getInt(6)),
        p.workspace(),
        p.member(),
        Math.min(p.end(), end),
        end);
  }

  private void evaluate(Point p, long end, List<Event> events) {
    var f = Behaviour.window(events, end, 3600);
    int rule = Behaviour.rules(f);
    var evidence =
        Map.of(
            "version",
            "behaviour-v1",
            "hour",
            f,
            "shortWindow",
            Behaviour.window(events, end, 600),
            "day",
            Behaviour.window(events, end, 86400),
            "rules",
            rule,
            "contributions",
            Behaviour.contributions(f),
            "fuzzy",
            Behaviour.fuzzy(f),
            "vector",
            f.vector());
    db.update(
        """
 INSERT INTO analytics_assessments(workspace,member,hour_start,observed,evidence,state)
 VALUES(?,?,date_trunc('hour',to_timestamp(?),'UTC'),to_timestamp(?),?::jsonb,?)
 ON CONFLICT(workspace,member,hour_start) DO UPDATE SET
 observed=excluded.observed,evidence=excluded.evidence,state=excluded.state,forest=NULL
 WHERE analytics_assessments.state='OBSERVED' AND analytics_assessments.observed<=excluded.observed
 """,
        p.workspace(),
        p.member(),
        end,
        end,
        remote.json.writeValueAsString(evidence),
        rule > 90 ? "OPEN" : "OBSERVED");
  }

  final Telemetry.Samples inference = new Telemetry.Samples(1024);

  void enrich() {
    var jobs =
        db.queryForList(
            "SELECT id,workspace,observed,evidence->'vector' AS vector FROM analytics_assessments WHERE forest IS NULL ORDER BY observed LIMIT 128");
    if (jobs.isEmpty()) return;
    long start = System.nanoTime();
    var results =
        remote.call(
            "POST",
            "http://forest:8090/batch",
            jobs.stream().map(j -> remote.json.readTree(j.get("vector").toString())).toList());
    inference.record((System.nanoTime() - start) / 1e6);
    if (!results.isArray() || results.size() != jobs.size())
      throw new IllegalStateException("Incomplete scores");
    var updates = new ArrayList<Object[]>();
    for (var job : jobs) {
      var result = results.get(updates.size());
      if (!"if-v2-seed-721".equals(result.path("version").asString())
          || !result.path("score").isNumber()
          || result.path("median").size() != 9)
        throw new IllegalStateException("Model contract mismatch");
      updates.add(
          new Object[] {
            remote.json.writeValueAsString(result),
            (System.nanoTime() - start) / 1e6,
            job.get("workspace"),
            job.get("id"),
            job.get("observed"),
            job.get("vector").toString()
          });
    }
    db.batchUpdate(
        """
 UPDATE analytics_assessments SET forest=?::jsonb || jsonb_build_object('elapsedMs',?::float8)
 WHERE workspace=? AND id=? AND observed=? AND evidence->'vector'=?::jsonb AND forest IS NULL
 """,
        updates);
  }
}
