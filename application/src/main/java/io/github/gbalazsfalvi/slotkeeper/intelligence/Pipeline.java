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
          8, Thread.ofPlatform().daemon().name("analytics-", 0).factory());
  private final String mode;
  final Relay relay;
  final Assessments scores;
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
      @Value("${slotkeeper.alerts.bootstrap}") String broker,
      @Value("${slotkeeper.analytics.mode:embedded}") String mode) {
    this.mode = mode;
    this.db = new JdbcTemplate(source);
    this.rejections = rejections;
    this.remote = new Remote(json);
    this.relay = new Relay(db, broker);
    this.index = new SearchIndex(db, remote);
    this.scores = new Assessments(db, tx, remote);
  }

  @PostConstruct
  void start() {

    schedule("counters", rejections::flush, 3000);
    if ("api".equals(mode)) return;
    if (!"embedded".equals(mode)) throw new IllegalArgumentException("Invalid analytics mode");
    schedule("publisher", this::publish, 2000);
    schedule("broker", relay::consume, 2000);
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

  void schedule(String name, Job job, int interval) {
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

  void publish() throws Exception {
    // Successful reconnects enter a long-lived loop. Clear stale retry status
    // on the first successful lease cycle rather than waiting for its return.
    relay.publish(() -> unavailable.remove("publisher"));
  }

  void connectBookings(Telemetry telemetry, boolean worker) {
    var contract = new BookingContract();
    if (worker) {
      for (var plan : DeliveryPlan.values()) {
        String task = "bookings-" + plan.name;
        var subscriber = new BookingSubscriber(db, contract, plan);
        telemetry.gauge("booking_" + plan.name + "_lag", subscriber.lag::get);
        telemetry.gauge("booking_" + plan.name + "_retries", subscriber.retries::get);
        telemetry.gauge("booking_" + plan.name + "_dead_letters", subscriber.letters::get);
        unavailable.add(task);
        schedule(task, () -> subscriber.run(() -> unavailable.remove(task)), 1500);
      }
    } else {
      var publisher = new BookingPublisher(db, contract);
      unavailable.add("bookings");
      schedule("bookings", () -> publisher.run(() -> unavailable.remove("bookings")), 1500);
    }
  }

  boolean healthy() {
    return unavailable.stream()
        .allMatch(
            name ->
                name.equals("retention")
                    || name.equals("metrics")
                    || name.equals("broker") && relay.lag.get() >= 0);
  }

  Set<String> unavailable() {
    var result = new TreeSet<>(unavailable);
    if ("api".equals(mode)) {
      for (String role : List.of("worker", "publisher")) {
        if (!Boolean.TRUE.equals(
            db.queryForObject(
                "SELECT EXISTS(SELECT 1 FROM analytics_nodes WHERE role=? AND heartbeat>now()-interval '20 seconds' AND healthy)",
                Boolean.class,
                role))) result.add(role);
      }
      return result;
    }
    if (relay.lag.get() >= 0) result.remove("broker");
    else result.add("broker");
    return result;
  }

  void prune() {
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

  void metrics() {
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
