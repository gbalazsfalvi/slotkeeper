package io.github.gbalazsfalvi.slotkeeper.admission;

import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.ReservationView;
import java.time.Instant;
import java.util.UUID;

/** Browser-independent orchestration boundary; production composition always requires a permit. */
@FunctionalInterface
public interface HoldCreation {
  /**
   * Recovers an exact receipt or obtains and atomically redeems fresh signed authority.
   *
   * @param actor trusted session identity
   * @param workspace currently authorized scope
   * @param room selected room
   * @param start exact normalized start
   * @param key validated idempotency key
   * @return committed owned view
   */
  ReservationView create(Actor actor, UUID workspace, UUID room, Instant start, String key);
}
