package io.github.gbalazsfalvi.slotkeeper.http;

import static org.junit.jupiter.api.Assertions.*;

import io.micrometer.core.instrument.MeterRegistry;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.apache.kafka.common.serialization.*;

/**
 * Observes the actual wire with an independent group before injecting a malformed copy and replay.
 */
final class AlertReplayProbe {
  private static final String TOPIC = "slotkeeper.slot-released.v1";

  private AlertReplayProbe() {}

  static void verify(String broker, MeterRegistry metrics, String slot, String event)
      throws Exception {
    byte[] key = slot.getBytes(StandardCharsets.US_ASCII);
    byte[] pointer = event.getBytes(StandardCharsets.US_ASCII);
    try (var reader =
            new KafkaConsumer<>(
                Map.of(
                    "bootstrap.servers",
                    broker,
                    "group.id",
                    "slotkeeper-test-" + UUID.randomUUID(),
                    "enable.auto.commit",
                    false,
                    "auto.offset.reset",
                    "earliest"),
                new ByteArrayDeserializer(),
                new ByteArrayDeserializer());
        var writer =
            new KafkaProducer<>(
                Map.of("bootstrap.servers", broker, "max.block.ms", 5000),
                new ByteArraySerializer(),
                new ByteArraySerializer())) {
      reader.subscribe(List.of(TOPIC));
      var records = reader.poll(Duration.ofSeconds(15));
      assertFalse(records.isEmpty(), "No release was observable in Kafka");
      var record = records.iterator().next();
      assertArrayEquals(key, record.key());
      assertArrayEquals(pointer, record.value());
      assertFalse(record.headers().iterator().hasNext());
      // A malformed event must not block the valid record behind it in the same partition.
      writer
          .send(new ProducerRecord<>(TOPIC, record.partition(), key, new byte[] {1}))
          .get(10, TimeUnit.SECONDS);
      writer
          .send(new ProducerRecord<>(TOPIC, record.partition(), key, pointer))
          .get(10, TimeUnit.SECONDS);
      long limit = System.nanoTime() + Duration.ofSeconds(15).toNanos();
      while (metrics.counter("slotkeeper.alerts.invalid").count() < 1
          || metrics.counter("slotkeeper.alerts.ignored").count() < 1) {
        assertTrue(
            System.nanoTime() < limit, "The consumer did not pass the malformed record and replay");
        Thread.sleep(100);
      }
      assertEquals(1, metrics.counter("slotkeeper.alerts.delivered").count());
    }
  }
}
