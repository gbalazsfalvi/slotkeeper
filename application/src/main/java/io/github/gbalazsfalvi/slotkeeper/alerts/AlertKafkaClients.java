package io.github.gbalazsfalvi.slotkeeper.alerts;

import static io.github.gbalazsfalvi.slotkeeper.alerts.ReleaseMessage.TOPIC;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.admin.Admin;
import org.apache.kafka.clients.admin.NewTopic;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.clients.producer.KafkaProducer;
import org.apache.kafka.common.errors.TopicExistsException;
import org.apache.kafka.common.serialization.*;

/** Local KRaft defaults. The broker is on a private Compose network with no published ports. */
public final class AlertKafkaClients {
  private final String topicName;
  private final String group;

  /**
   * Configure an internal, independent pointer stream.
   *
   * @param bootstrap broker address
   * @param topicName versioned topic
   * @param group consumer identity
   */
  public AlertKafkaClients(String bootstrap, String topicName, String group) {
    this.bootstrap = bootstrap;
    this.topicName = topicName;
    this.group = group;
  }

  private final String bootstrap;

  AlertKafkaClients(String bootstrap) {
    this(bootstrap, TOPIC, "slotkeeper.alert-inbox.v1");
  }

  /**
   * Provision a bounded topic, tolerating concurrent creation.
   *
   * @throws InterruptedException on shutdown
   * @throws ExecutionException on broker failure
   * @throws TimeoutException on unavailable broker
   */
  public void ensureTopic() throws InterruptedException, ExecutionException, TimeoutException {
    Admin admin =
        Admin.create(
            Map.of(
                "bootstrap.servers",
                bootstrap,
                "request.timeout.ms",
                3000,
                "default.api.timeout.ms",
                6000));
    try {
      var topic =
          new NewTopic(topicName, 3, (short) 1)
              .configs(Map.of("retention.ms", "86400000", "segment.ms", "3600000"));
      admin.createTopics(List.of(topic)).all().get(7, TimeUnit.SECONDS);
    } catch (ExecutionException failed) {
      // Both receivers can start at the same time.
      if (!(failed.getCause() instanceof TopicExistsException)) throw failed;
    } finally {
      admin.close(Duration.ofSeconds(1));
    }
  }

  /**
   * Open a private broker client.
   *
   * @return owned producer
   */
  public KafkaProducer<byte[], byte[]> producer() {
    return new KafkaProducer<>(
        Map.of(
            "bootstrap.servers",
            bootstrap,
            "acks",
            "all",
            "enable.idempotence",
            true,
            "max.block.ms",
            3000,
            "delivery.timeout.ms",
            8000,
            "request.timeout.ms",
            3000,
            "buffer.memory",
            1048576L),
        new ByteArraySerializer(),
        new ByteArraySerializer());
  }

  /**
   * Open a private broker client.
   *
   * @return owned consumer
   */
  public KafkaConsumer<byte[], byte[]> consumer() {
    return consumer(8);
  }

  /**
   * Open a consumer with an explicit receipt batch limit.
   *
   * @param limit maximum records per poll
   * @return owned client
   */
  public KafkaConsumer<byte[], byte[]> consumer(int limit) {
    return new KafkaConsumer<>(
        Map.of(
            "bootstrap.servers",
            bootstrap,
            "group.id",
            group,
            "enable.auto.commit",
            false,
            "auto.offset.reset",
            "earliest",
            "allow.auto.create.topics",
            false,
            "max.poll.records",
            limit,
            "max.partition.fetch.bytes",
            65536,
            "fetch.max.bytes",
            262144),
        new ByteArrayDeserializer(),
        new ByteArrayDeserializer());
  }
}
