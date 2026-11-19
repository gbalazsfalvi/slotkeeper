package io.github.gbalazsfalvi.slotkeeper.persistence;

import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import java.time.Instant;
import java.util.*;
import javax.sql.DataSource;

/** Explicit authority fixtures for domain/JDBC tests, never packaged with the product. */
final class TestPermits {
  private TestPermits() {}

  static HoldPermit issue(
      DataSource owner, Actor actor, UUID workspace, UUID room, Instant start, String key) {
    var intent = HoldIntent.of(actor, workspace, room, start, key);
    long now;
    try (var clock = new DatabaseTime(owner)) {
      now = clock.now().getEpochSecond();
    }
    // Stable test metadata makes retries reproducible; production nonces use SecureRandom.
    byte[] bytes =
        UUID.nameUUIDFromBytes(intent.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8))
            .toString()
            .substring(0, 16)
            .getBytes(java.nio.charset.StandardCharsets.US_ASCII);
    return new HoldPermit(
        "urn:fixture:issuer",
        "fixture-key",
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes),
        intent,
        now,
        now + 30);
  }
}
