package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static java.nio.charset.StandardCharsets.US_ASCII;

import io.github.gbalazsfalvi.slotkeeper.alerts.AlertKafkaClients;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.springframework.jdbc.core.JdbcTemplate;

/** Outbox delivery uses UUID pointers. A consumed offset cannot create a business event. */
final class Relay {
  private static final String TOPIC = "slotkeeper.booking-analytics.v1";
  private final JdbcTemplate db;
  private final AlertKafkaClients clients;
  final AtomicLong lag = new AtomicLong(-1);

  Relay(JdbcTemplate db, String bootstrap) {
    this.db = db;
    clients = new AlertKafkaClients(bootstrap, TOPIC, "slotkeeper.intelligence.v1");
  }

  void publish(Runnable onReady) throws Exception {
    clients.ensureTopic();
    try (var producer = clients.producer()) {
      while (!Thread.currentThread().isInterrupted()) {
        // Claim with a bounded lease. No SQL lock survives the trip to the broker.
        var claims =
            db.query(
                """
 UPDATE analytics_events SET due=now()+interval '30 seconds' WHERE id IN
 (SELECT id FROM analytics_events WHERE envelope IS NULL AND received IS NULL AND due<=now() ORDER BY due,id LIMIT 1024 FOR UPDATE SKIP LOCKED)
 RETURNING id,workspace,member
 """,
                (r, n) ->
                    new ProducerRecord<byte[], byte[]>(
                        TOPIC,
                        (r.getString(2) + ":" + r.getString(3)).getBytes(US_ASCII),
                        r.getString(1).getBytes(US_ASCII)));
        var pending = claims.stream().map(producer::send).toList();
        for (var ack : pending) ack.get(10, TimeUnit.SECONDS);

        onReady.run();
        if (claims.isEmpty()) Thread.sleep(100);
      }
    }
  }

  void consume() throws Exception {
    clients.ensureTopic();
    try (var consumer = clients.consumer(1024)) {
      consumer.subscribe(List.of(TOPIC));
      while (!Thread.currentThread().isInterrupted()) {
        var receipts = new ArrayList<Object[]>();
        var records = consumer.poll(Duration.ofMillis(350));
        for (var r : records) {
          String id =
              r.value() != null && r.value().length == 36 ? new String(r.value(), US_ASCII) : "";
          String key = r.key() != null && r.key().length == 61 ? new String(r.key(), US_ASCII) : "";
          if (!id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
              || !key.matches("[0-9a-f-]{36}:[0-9a-f]{24}")) {
            db.update(
                "INSERT INTO analytics_quarantine(partition_id,record_offset) VALUES(?,?) ON CONFLICT DO NOTHING",
                r.partition(),
                r.offset());
            continue;
          }
          receipts.add(new Object[] {UUID.fromString(id), key});
        }
        // Replaying a committed batch after a crash cannot advance receipt time.
        if (!receipts.isEmpty())
          db.batchUpdate(
              "UPDATE analytics_events SET received=clock_timestamp() WHERE envelope IS NULL AND id=? AND workspace::text||':'||member=? AND received IS NULL",
              receipts);
        if (!records.isEmpty()) consumer.commitSync(Duration.ofSeconds(4));
        long count = 0;
        for (var part : consumer.assignment()) count += consumer.currentLag(part).orElse(0);
        lag.set(consumer.assignment().isEmpty() ? -1 : count);
      }
    } finally {
      lag.set(-1);
    }
  }
}
