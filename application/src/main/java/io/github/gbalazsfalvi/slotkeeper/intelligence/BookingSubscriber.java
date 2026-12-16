package io.github.gbalazsfalvi.slotkeeper.intelligence;

import io.github.gbalazsfalvi.slotkeeper.alerts.AlertKafkaClients;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.clients.producer.*;
import org.apache.kafka.common.TopicPartition;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;

/** One purpose per consumer group. Only the matching receipt releases its downstream work. */
final class BookingSubscriber {
  private final JdbcTemplate db;
  private final BookingContract contract;
  private final DeliveryPlan plan;
  final AtomicLong lag = new AtomicLong(-1);
  final AtomicLong retries = new AtomicLong();
  final AtomicLong letters = new AtomicLong();

  BookingSubscriber(JdbcTemplate db, BookingContract contract, DeliveryPlan plan) {
    this.db = db;
    this.contract = contract;
    this.plan = plan;
  }

  void run(Runnable online) throws Exception {
    var clients = new AlertKafkaClients("kafka:9092", BookingContract.TOPIC, plan.group());
    for (String name : List.of(plan.retry(), plan.dead()))
      new AlertKafkaClients("kafka:9092", name, plan.group()).ensureTopic();
    var wire = new BookingWire(contract, new BookingRegistry(contract).lookup());
    try (var consumer = clients.consumer(128);
        var producer = clients.producer()) {
      consumer.subscribe(List.of(BookingContract.TOPIC, plan.retry()));
      var paused = new HashMap<TopicPartition, Long>();
      while (!Thread.currentThread().isInterrupted()) {
        // Defer only this retry partition. Continue polling the main topic during backoff.
        paused
            .entrySet()
            .removeIf(
                e -> {
                  if (!consumer.assignment().contains(e.getKey())) return true;
                  if (e.getValue() > System.currentTimeMillis()) return false;
                  consumer.resume(Set.of(e.getKey()));
                  return true;
                });
        var batch = consumer.poll(Duration.ofMillis(250));
        for (var partition : batch.partitions()) {
          var ready = new ArrayList<Pending>();
          for (var record : batch.records(partition)) {
            long now = System.currentTimeMillis();
            BookingWire.Delivery delivery;
            try {
              delivery = wire.read(record, plan, now);
            } catch (BookingContract.Invalid malformed) {
              send(producer, wire.dead(plan, record, null, "INVALID_RECORD"));
              letters.incrementAndGet();
              continue;
            }
            long due = delivery.due();
            if (due > now) {
              consumer.seek(partition, record.offset());
              consumer.pause(Set.of(partition));
              paused.put(partition, due);
              break;
            }
            ready.add(new Pending(record, delivery));
            // A retry isolates a single record even when the initial batch failed together.
            if (delivery.attempt() > 0) {
              handoff(wire, producer, ready);
              ready.clear();
            }
          }
          if (!ready.isEmpty()) handoff(wire, producer, ready);
        }
        // Every advanced offset now has a durable receipt or a broker-acknowledged failure route.
        if (!batch.isEmpty()) consumer.commitSync(Duration.ofSeconds(4));
        if (!consumer.assignment().isEmpty()) {
          long pending = 0;
          for (var part : consumer.assignment()) pending += consumer.currentLag(part).orElse(0);
          lag.set(pending);
          online.run();
        }
      }
    } finally {
      lag.set(-1);
    }
  }

  private record Pending(ConsumerRecord<byte[], byte[]> record, BookingWire.Delivery delivery) {}

  private void handoff(BookingWire wire, Producer<byte[], byte[]> producer, List<Pending> items)
      throws Exception {
    // One JDBC batch per source partition. Even a partially applied batch is safe to redeliver.
    String sql =
        plan == DeliveryPlan.SEARCH
            ? "UPDATE analytics_events SET received=clock_timestamp() WHERE id=? AND envelope=?::jsonb AND received IS NULL"
            : "UPDATE analytics_events SET risk_received=clock_timestamp() WHERE id=? AND envelope=?::jsonb AND risk_received IS NULL";
    int[] counts;
    try {
      counts =
          db.batchUpdate(
              sql,
              items.stream()
                  .map(p -> p.delivery().event())
                  .map(e -> new Object[] {e.id(), e.json()})
                  .toList());
    } catch (DataAccessException failure) {
      for (var item : items) retryOrPark(wire, producer, item);
      return;
    }
    for (int i = 0; i < counts.length; i++) {
      if (counts[i] == 1) continue;
      var item = items.get(i);
      var event = item.delivery().event();
      // A zero count can also mean an idempotent replay. Require exact snapshot equality.
      boolean replay;
      try {
        replay =
            Boolean.TRUE.equals(
                db.queryForObject(
                    "SELECT EXISTS(SELECT FROM analytics_events WHERE id=? AND envelope=?::jsonb AND "
                        + (plan == DeliveryPlan.SEARCH ? "received" : "risk_received")
                        + " IS NOT NULL)",
                    Boolean.class,
                    event.id(),
                    event.json()));
      } catch (DataAccessException failure) {
        retryOrPark(wire, producer, item);
        continue;
      }
      if (!replay) {
        send(producer, wire.dead(plan, item.record(), item.delivery(), "SOURCE_MISMATCH"));
        letters.incrementAndGet();
      }
    }
  }

  private void retryOrPark(BookingWire wire, Producer<byte[], byte[]> producer, Pending item)
      throws Exception {
    var delivery = item.delivery();
    if (delivery.attempt() < DeliveryPlan.MAX_RETRIES) {
      send(producer, wire.retry(plan, delivery, System.currentTimeMillis()));
      retries.incrementAndGet();
    } else {
      send(producer, wire.dead(plan, item.record(), delivery, "HANDOFF_EXHAUSTED"));
      letters.incrementAndGet();
    }
  }

  private static void send(Producer<byte[], byte[]> producer, ProducerRecord<byte[], byte[]> record)
      throws Exception {
    producer.send(record).get(10, TimeUnit.SECONDS);
  }
}
