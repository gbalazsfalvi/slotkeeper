package io.github.gbalazsfalvi.slotkeeper.core.alert;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import java.time.Instant;
import java.util.UUID;

/** A watch follows one assignment. It never grants priority or permission to book. */
public final class SlotAlertPolicy {
  /** All future watches count, including delivered ones until dismissed. */
  public static final int LIMIT = 8;

  private SlotAlertPolicy() {}

  /** Snapshot of the slot at read time, relative to the assignment originally watched. */
  public enum Occupancy {
    /** The watched hold or confirmed booking is live. */
    ORIGINAL,
    /** No effective assignment. */
    FREE,
    /** Another assignment is live. */
    REPLACED,
    /** Room disabled. */
    DISABLED
  }

  /** Member-facing state, with no information identifying the previous holder. */
  public enum State {
    /** Waiting for the original assignment to end. */
    WATCHING,
    /** The assignment ended but its event has not yet been consumed. */
    PENDING,
    /** Delivered, and available at the time of this read. */
    OPEN,
    /** Delivered, but already assigned again. */
    TAKEN,
    /** No new holds are allowed in this room. */
    UNAVAILABLE
  }

  /**
   * Binds a subscription to a locked, currently occupied slot.
   *
   * @param actor authenticated subscriber
   * @param slot locked room and slot
   * @param now fresh booking time
   * @return the private assignment identity used to match exactly one release
   */
  public static UUID requireTarget(Actor actor, SlotSnapshot slot, Instant now) {
    var assigned = slot.assignment();
    if (!slot.room().enabled()
        || !slot.startAt().isAfter(now)
        || assigned == null
        || assigned.ownerId().equals(actor.userId())) {
      throw new RuleViolation(ProblemCode.INVALID_STATE);
    }
    return switch (assigned.effectiveStatus(now)) {
      case HELD, CONFIRMED -> assigned.id();
      case CANCELLED, EXPIRED -> throw new RuleViolation(ProblemCode.INVALID_STATE);
    };
  }

  /**
   * Combines durable delivery with current availability. An old release is never a grant.
   *
   * @param delivered whether the release has been processed
   * @param occupancy fresh scoped slot projection
   * @return current display state
   */
  public static State state(boolean delivered, Occupancy occupancy) {
    return switch (occupancy) {
      case DISABLED -> State.UNAVAILABLE;
      case ORIGINAL -> State.WATCHING;
      case FREE -> delivered ? State.OPEN : State.PENDING;
      case REPLACED -> delivered ? State.TAKEN : State.PENDING;
    };
  }
}
