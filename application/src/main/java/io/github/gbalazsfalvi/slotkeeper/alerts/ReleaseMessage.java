package io.github.gbalazsfalvi.slotkeeper.alerts;

import static java.nio.charset.StandardCharsets.US_ASCII;

import io.github.gbalazsfalvi.slotkeeper.persistence.ReleaseOutbox.Release;
import java.util.*;
import org.apache.kafka.clients.producer.ProducerRecord;

/** V1 is a notification pointer, never a trusted description of recipients or booking state. */
final class ReleaseMessage {
  static final String TOPIC = "slotkeeper.slot-released.v1";

  private ReleaseMessage() {}

  static ProducerRecord<byte[], byte[]> encode(Release release) {
    return new ProducerRecord<>(
        TOPIC,
        release.slotId().toString().getBytes(US_ASCII),
        release.eventId().toString().getBytes(US_ASCII));
  }

  static Optional<Release> decode(byte[] key, byte[] value) {
    return identifier(key)
        .flatMap(slot -> identifier(value).map(event -> new Release(slot, event)));
  }

  private static Optional<UUID> identifier(byte[] bytes) {
    if (bytes == null || bytes.length != 36) return Optional.empty();
    String text = new String(bytes, US_ASCII);
    try {
      UUID id = UUID.fromString(text);
      return id.toString().equals(text) ? Optional.of(id) : Optional.empty();
    } catch (IllegalArgumentException invalid) {
      return Optional.empty();
    }
  }
}
