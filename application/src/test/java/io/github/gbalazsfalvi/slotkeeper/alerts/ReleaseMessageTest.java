package io.github.gbalazsfalvi.slotkeeper.alerts;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.persistence.ReleaseOutbox.Release;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReleaseMessageTest {
  @Test
  void wireFormatIsTwoCanonicalIdentifiersWithoutSubscriberOrOwnerDetails() {
    var release = new Release(UUID.randomUUID(), UUID.randomUUID());
    var record = ReleaseMessage.encode(release);
    assertEquals("slotkeeper.slot-released.v1", record.topic());
    assertEquals(release.slotId().toString(), new String(record.key(), StandardCharsets.US_ASCII));
    assertEquals(
        release.eventId().toString(), new String(record.value(), StandardCharsets.US_ASCII));
    assertFalse(record.headers().iterator().hasNext());
    assertEquals(release, ReleaseMessage.decode(record.key(), record.value()).orElseThrow());
  }

  @Test
  void aTombstoneShortUuidOrNonCanonicalKeyCanNeverSupplyARecipient() {
    var id = "76543210-0000-4000-abcd-000000000001".getBytes(StandardCharsets.US_ASCII);
    for (byte[] invalid :
        new byte[][] {
          null,
          new byte[0],
          new byte[3500],
          new byte[36],
          "1-1-1-1-1".getBytes(StandardCharsets.US_ASCII),
          "76543210-0000-4000-ABCD-000000000001".getBytes(StandardCharsets.US_ASCII)
        }) {
      assertTrue(ReleaseMessage.decode(invalid, id).isEmpty());
      assertTrue(ReleaseMessage.decode(id, invalid).isEmpty());
    }
  }
}
