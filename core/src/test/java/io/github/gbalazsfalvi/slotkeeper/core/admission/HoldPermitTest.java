package io.github.gbalazsfalvi.slotkeeper.core.admission;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;

/** Decision-time and immutable intent rules are independent from a cryptographic library. */
class HoldPermitTest {
  private static final Actor ACTOR = new Actor(UUID.randomUUID());
  private static final UUID WORKSPACE = UUID.randomUUID(), ROOM = UUID.randomUUID();
  private static final Instant START = Instant.parse("2026-11-20T10:00:00Z");

  @Test
  void normalizesTheTrustedIntentAndHashesOnlyTheValidatedAsciiKey() {
    HoldIntent one = HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "a-valid-request");
    assertEquals(96, one.keyDigest().length());
    assertEquals(one, HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "a-valid-request"));
    assertNotEquals(
        one.keyDigest(),
        HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "another-request").keyDigest());
    assertEquals(
        ProblemCode.VALIDATION_ERROR,
        assertThrows(
                RuleViolation.class, () -> HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "short"))
            .code());
  }

  @Test
  void excludesTheExactExpiryAndRejectsFutureIssuanceAndDifferentBinding() {
    HoldIntent intent = HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "a-valid-request");
    HoldPermit permit =
        new HoldPermit("urn:issuer:test", "key-one", "ABEiM0RVZneImaq7zN3u_w", intent, 100, 130);
    permit.requireMatches(intent);
    permit.requireLiveAt(Instant.ofEpochSecond(100));
    permit.requireLiveAt(Instant.ofEpochSecond(129, 999_999_999));
    assertEquals(
        ProblemCode.ADMISSION_EXPIRED,
        assertThrows(RuleViolation.class, () -> permit.requireLiveAt(Instant.ofEpochSecond(130)))
            .code());
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(RuleViolation.class, () -> permit.requireLiveAt(Instant.ofEpochSecond(99)))
            .code());
    assertEquals(
        ProblemCode.ADMISSION_REJECTED,
        assertThrows(
                RuleViolation.class,
                () ->
                    permit.requireMatches(
                        HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "different-request")))
            .code());
  }

  @Test
  void rejectsUnboundedLifetimesAndNoncanonicalNonces() {
    HoldIntent intent = HoldIntent.of(ACTOR, WORKSPACE, ROOM, START, "a-valid-request");
    for (long[] bounds :
        List.of(
            new long[] {-1, 1},
            new long[] {100, 100},
            new long[] {100, 131},
            new long[] {Long.MAX_VALUE - 1, Long.MAX_VALUE})) {
      assertThrows(
          IllegalArgumentException.class,
          () ->
              new HoldPermit(
                  "urn:issuer:test",
                  "key-one",
                  "ABEiM0RVZneImaq7zN3u_w",
                  intent,
                  bounds[0],
                  bounds[1]));
    }
    for (String nonce : List.of("short", "ABEiM0RVZneImaq7zN3u_x", "ABEiM0RVZneImaq7zN3u_w=")) {
      assertThrows(
          IllegalArgumentException.class,
          () -> new HoldPermit("urn:issuer:test", "key-one", nonce, intent, 100, 130));
    }
  }
}
