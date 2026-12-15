package io.github.gbalazsfalvi.slotkeeper.alerts;

import static io.github.gbalazsfalvi.slotkeeper.alerts.ReleaseMessage.TOPIC;

import io.github.gbalazsfalvi.slotkeeper.persistence.ReleaseOutbox;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.CloseOptions;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Two isolated loops: even a stalled broker cannot occupy the booking, expiry or HTTP threads.
 * PostgreSQL owns the durable retry and deduplication boundaries, Kafka distributes the work.
 */
@Component
final class AlertDelivery {
  private static final Logger LOG = LoggerFactory.getLogger(AlertDelivery.class);
  private final ReleaseOutbox queue;
  private final MeterRegistry metrics;
  private final AlertKafkaClients clients;
  private final ExecutorService workers =
      Executors.newFixedThreadPool(
          2, Thread.ofPlatform().daemon().name("slot-alerts-", 0).factory());
  private volatile boolean running;

  AlertDelivery(
      ReleaseOutbox queue,
      MeterRegistry metrics,
      @Value("${slotkeeper.alerts.bootstrap:}") String bootstrap) {
    this.queue = queue;
    this.metrics = metrics;
    clients = bootstrap.isBlank() ? null : new AlertKafkaClients(bootstrap);
  }

  @PostConstruct
  void start() {
    if (clients == null) return;
    running = true;
    workers.execute(() -> supervise("publisher", this::publish));
    workers.execute(() -> supervise("consumer", this::consume));
  }

  private void supervise(String role, Loop loop) {
    while (running && !Thread.currentThread().isInterrupted()) {
      try {
        loop.run();
      } catch (InterruptedException stopped) {
        Thread.currentThread().interrupt();
      } catch (Exception failure) {
        if (!running) return;
        // Never log record bytes, SQL, broker endpoints or connection properties.
        metrics.counter("slotkeeper.alerts.restarts", "role", role).increment();
        LOG.warn("Slot alert {} deferred ({})", role, failure.getClass().getSimpleName());
        try {
          Thread.sleep(3000);
        } catch (InterruptedException stopped) {
          Thread.currentThread().interrupt();
        }
      }
    }
  }

  private void publish() throws InterruptedException, ExecutionException, TimeoutException {
    clients.ensureTopic();
    var producer = clients.producer();
    try {
      while (running) {
        var release = queue.claim();
        if (release.isEmpty()) {
          Thread.sleep(500);
          continue;
        }
        // One in-flight record per publisher. An ambiguous send keeps its lease for retry.
        producer.send(ReleaseMessage.encode(release.get())).get(10, TimeUnit.SECONDS);
        metrics.counter("slotkeeper.alerts.published").increment();
      }
    } finally {
      producer.close(Duration.ofSeconds(1));
    }
  }

  private void consume() {
    var consumer = clients.consumer();
    try {
      consumer.subscribe(List.of(TOPIC));
      while (running) {
        var records = consumer.poll(Duration.ofMillis(500));
        if (records.isEmpty()) continue;
        for (var record : records) {
          var release = ReleaseMessage.decode(record.key(), record.value());
          if (release.isEmpty()) {
            metrics.counter("slotkeeper.alerts.invalid").increment();
            continue;
          }
          int changed = queue.deliver(release.get().slotId(), release.get().eventId());
          metrics.counter("slotkeeper.alerts.delivered").increment(changed);
          if (changed == 0) metrics.counter("slotkeeper.alerts.ignored").increment();
        }
        // Any earlier exception closes this consumer. A new one must start at the last
        // committed offset, rather than silently moving past an unprocessed poll batch.
        consumer.commitSync(Duration.ofSeconds(5));
      }
    } finally {
      consumer.close(CloseOptions.timeout(Duration.ofSeconds(2)));
    }
  }

  @PreDestroy
  void stop() {
    running = false;
    workers.shutdown();
    try {
      if (!workers.awaitTermination(4, TimeUnit.SECONDS)) workers.shutdownNow();
    } catch (InterruptedException stopped) {
      workers.shutdownNow();
      Thread.currentThread().interrupt();
    }
  }

  @FunctionalInterface
  private interface Loop {
    void run() throws Exception;
  }
}
