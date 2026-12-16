package io.github.gbalazsfalvi.slotkeeper.intelligence;

import com.sun.net.httpserver.HttpServer;
import com.zaxxer.hikari.HikariDataSource;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.DoubleSupplier;

/** Internal Prometheus text endpoint. Only explicitly named numeric gauges leave this JVM. */
final class Telemetry implements AutoCloseable {
  private final SimpleMeterRegistry registry = new SimpleMeterRegistry();
  private final List<DoubleSupplier> suppliers = new ArrayList<>();
  private final HttpServer server;

  /** Nearest-rank quantiles over a fixed-size ring, never a lifetime percentile. */
  static final class Samples {
    private final double[] ring;
    private int next;
    private int size;

    Samples(int capacity) {
      ring = new double[capacity];
    }

    synchronized void record(double value) {
      ring[next] = value;
      next = (next + 1) % ring.length;
      size = Math.min(size + 1, ring.length);
    }

    synchronized double quantile(double q) {
      if (size == 0) return Double.NaN;
      var samples = Arrays.copyOf(ring, size);
      Arrays.sort(samples);
      return samples[(int) Math.ceil(q * size) - 1];
    }
  }

  Telemetry(HikariDataSource pool) {
    gauge("pool_active", () -> pool.getHikariPoolMXBean().getActiveConnections());
    gauge("pool_idle", () -> pool.getHikariPoolMXBean().getIdleConnections());
    gauge("pool_waiting", () -> pool.getHikariPoolMXBean().getThreadsAwaitingConnection());
    try {
      server = HttpServer.create(new InetSocketAddress(9111), 8);
      server.createContext(
          "/metrics",
          exchange -> {
            try (exchange) {
              StringBuilder body = new StringBuilder();
              for (var metric : registry.getMeters()) {
                var gauge = (io.micrometer.core.instrument.Gauge) metric;
                body.append(gauge.getId().getName()).append(" ").append(gauge.value()).append("\n");
              }
              byte[] bytes = body.toString().getBytes(StandardCharsets.UTF_8);
              exchange
                  .getResponseHeaders()
                  .set("Content-Type", "text/plain; version=0.0.4; charset=utf-8");
              exchange.sendResponseHeaders(200, bytes.length);
              exchange.getResponseBody().write(bytes);
            }
          });
      server.start();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  void gauge(String key, DoubleSupplier supplier) {
    suppliers.add(supplier);
    registry.gauge("slotkeeper_" + key, supplier, DoubleSupplier::getAsDouble);
  }

  void timings(String prefix, Samples samples) {
    for (int q : List.of(50, 95, 99))
      gauge(prefix + "_p" + q + "_ms", () -> samples.quantile(q / 100.0));
  }

  void observe(Pipeline pipeline, boolean worker) {
    if (worker) gauge("partition_lag", pipeline.relay.lag::get);
    gauge("retry_pending", () -> pipeline.healthy() ? 0 : 1);
    var state = new java.util.concurrent.ConcurrentHashMap<String, Number>();
    var query =
        worker
            ? """
 SELECT (SELECT count(*) FROM analytics_quarantine)+(SELECT count(*) FROM analytics_events WHERE failed) AS quarantine,
 (SELECT count(*) FROM analytics_events WHERE received IS NOT NULL AND indexed IS NULL) AS pending_index,
 (SELECT count(*) FROM analytics_events WHERE envelope IS NOT NULL AND received IS NULL) AS pending_search_receipts,
 (SELECT count(*) FROM analytics_events WHERE envelope IS NOT NULL AND risk_received IS NULL) AS pending_risk_receipts,
 (SELECT count(*) FROM analytics_assessments WHERE forest IS NULL) AS pending_inference,
 (SELECT coalesce(max(extract(epoch from now()-enqueued)),0) FROM analytics_events WHERE indexed IS NULL) AS oldest_index_seconds
 """
            : """
 SELECT count(*) AS outbox,coalesce(max(extract(epoch from now()-enqueued)),0) AS oldest_outbox_seconds
 FROM analytics_events WHERE (envelope IS NULL AND received IS NULL) OR (envelope IS NOT NULL AND published IS NULL)
 """;
    for (String key :
        worker
            ? List.of(
                "quarantine",
                "pending_search_receipts",
                "pending_risk_receipts",
                "pending_index",
                "pending_inference",
                "oldest_index_seconds")
            : List.of("outbox", "oldest_outbox_seconds")) {
      gauge(key, () -> state.getOrDefault(key, Double.NaN).doubleValue());
    }
    if (worker) {
      timings("forest_batch", pipeline.scores.inference);
      timings("index_bulk", pipeline.index.bulk);
    }
    pipeline.schedule(
        "telemetry",
        () -> {
          pipeline.db.queryForMap(query).forEach((key, value) -> state.put(key, (Number) value));
        },
        5000);
  }

  @Override
  public void close() {
    server.stop(0);
    registry.close();
  }
}
