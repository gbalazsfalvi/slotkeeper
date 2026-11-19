package io.github.gbalazsfalvi.slotkeeper.core.admission;

import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.IdempotencyScope;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.time.Instant;
import java.util.*;

/**
 * An immutable server-authorized hold intent; raw retry keys never enter a permit.
 *
 * @param actorId authenticated subject
 * @param workspaceId current authorized workspace
 * @param roomId selected scoped room
 * @param startAt exact normalized slot start
 * @param keyDigest lowercase SHA-384 of the validated ASCII retry key
 */
public record HoldIntent(
    UUID actorId, UUID workspaceId, UUID roomId, Instant startAt, String keyDigest) {
  /**
   * Checks the trusted value's structural invariants.
   *
   * @param actorId authenticated subject
   * @param workspaceId current authorized workspace
   * @param roomId selected scoped room
   * @param startAt exact normalized slot start
   * @param keyDigest lowercase SHA-384 retry-key digest
   */
  public HoldIntent {
    Objects.requireNonNull(actorId);
    Objects.requireNonNull(workspaceId);
    Objects.requireNonNull(roomId);
    Objects.requireNonNull(startAt);
    if (keyDigest == null || !keyDigest.matches("[0-9a-f]{96}"))
      throw new IllegalArgumentException("A canonical retry-key digest is required.");
  }

  /**
   * Validates the existing retry contract before deriving a signed identity.
   *
   * @param actor trusted session actor
   * @param workspace requested authorized workspace
   * @param room selected room
   * @param start exact slot start
   * @param key bounded ASCII idempotency key
   * @return a normalized intent without the raw key
   */
  public static HoldIntent of(Actor actor, UUID workspace, UUID room, Instant start, String key) {
    new IdempotencyScope(workspace, actor.userId(), IdempotencyScope.Operation.CREATE_HOLD, key);
    try {
      String digest =
          HexFormat.of()
              .formatHex(
                  MessageDigest.getInstance("SHA-384")
                      .digest(key.getBytes(StandardCharsets.US_ASCII)));
      return new HoldIntent(actor.userId(), workspace, room, start, digest);
    } catch (NoSuchAlgorithmException impossible) {
      throw new IllegalStateException("The required JDK digest is unavailable.", impossible);
    }
  }
}
