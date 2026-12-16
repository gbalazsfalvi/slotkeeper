package io.github.gbalazsfalvi.slotkeeper.intelligence;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

/** Independent workers keep retries out of booking and expiry executors. */
@Component
@ConditionalOnProperty(name = "slotkeeper.analytics.enabled", havingValue = "true")
final class Pipeline {
  private final ScheduledExecutorService workers =
      Executors.newScheduledThreadPool(
          6, Thread.ofPlatform().daemon().name("analytics-", 0).factory());
  private final Relay relay;
  private final Assessments scores;
  private final Rejections rejections;
  final SearchIndex index;
  final JdbcTemplate db;
  final Remote remote;
  private final Set<String> unavailable = ConcurrentHashMap.newKeySet();

  Pipeline(
      DataSource source,
      TransactionTemplate tx,
      JsonMapper json,
      Rejections rejections,
      @Value("${slotkeeper.alerts.bootstrap}") String broker) {
    this.db = new JdbcTemplate(source);
    this.rejections = rejections;
    this.remote = new Remote(json);
    this.relay = new Relay(db, broker);
    this.index = new SearchIndex(db, remote);
    this.scores = new Assessments(db, tx, remote);
  }

  @PostConstruct
  void start() {
    schedule("broker", relay::run, 2000);
    schedule("counters", rejections::flush, 3000);
    schedule("search", index::sync, 600);
    schedule("scoring", scores::update, 600);
    schedule("forest", scores::enrich, 1000);
    schedule("retention", this::prune, 3600000);
    schedule("metrics", this::metrics, 15000);
  }

  @FunctionalInterface
  interface Job {
    void run() throws Exception;
  }

  private void schedule(String name, Job job, int interval) {
    workers.scheduleWithFixedDelay(
        () -> {
          try {
            job.run();
            unavailable.remove(name);
          } catch (InterruptedException stopped) {
            Thread.currentThread().interrupt();
          } catch (Exception error) {
            if (unavailable.add(name))
              org.slf4j.LoggerFactory.getLogger(Pipeline.class)
                  .warn("Analytics {} retry pending ({})", name, error.getClass().getSimpleName());
          }
        },
        Math.min(interval, 10000),
        interval,
        TimeUnit.MILLISECONDS);
  }

  Set<String> unavailable() {
    var result = new TreeSet<>(unavailable);
    if (relay.lag.get() >= 0) result.remove("broker");
    else result.add("broker");
    return result;
  }

  private void prune() {
    db.update("DELETE FROM analytics_events WHERE happened<now()-interval '30 days'");
    db.update("DELETE FROM analytics_assessments WHERE observed<now()-interval '30 days'");
    db.update("DELETE FROM analytics_quarantine WHERE created<now()-interval '30 days'");
    if (remote.call("HEAD", SearchIndex.BASE + "_alias/" + SearchIndex.ALIAS, null) != null)
      index.prune();
    // A cold cluster does not have metrics until the first 15-second sample.
    if (remote.call("HEAD", SearchIndex.BASE + "booking-ops-v1", null) == null) return;
    remote.call(
        "POST",
        SearchIndex.BASE + "booking-ops-v1/_delete_by_query?conflicts=proceed",
        Map.of("query", Map.of("range", Map.of("at", Map.of("lt", "now-30d")))));
  }

  private void metrics() {
    var point = new LinkedHashMap<String, Object>();
    point.put("at", Instant.now().toString());
    point.put("lag", relay.lag.get());
    point.put("dropped", rejections.dropped());
    point.put(
        "pending",
        db.queryForObject(
            "SELECT count(*) FROM analytics_events WHERE indexed IS NULL", Long.class));
    point.put(
        "errors",
        db.queryForObject(
            "SELECT (SELECT count(*) FROM analytics_quarantine)+count(*) FROM analytics_events WHERE failed",
            Long.class));
    point.put(
        "events",
        db.queryForObject(
            "SELECT count(*) FROM analytics_events WHERE enqueued>now()-interval '1 minute'",
            Long.class));
    point.put(
        "modelMs",
        db.queryForObject(
            "SELECT avg((forest->>'elapsedMs')::float8) FROM analytics_assessments WHERE observed>now()-interval '1 hour'",
            Double.class));
    point.put("unavailable", unavailable().stream().filter(n -> !n.equals("metrics")).toList());
    remote.call("POST", SearchIndex.BASE + "booking-ops-v1/_doc", point);
  }

  @PreDestroy
  void close() {
    workers.shutdownNow();
  }
}
