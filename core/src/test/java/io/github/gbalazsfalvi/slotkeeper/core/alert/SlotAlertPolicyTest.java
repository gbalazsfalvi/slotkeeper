package io.github.gbalazsfalvi.slotkeeper.core.alert;

import static io.github.gbalazsfalvi.slotkeeper.core.alert.SlotAlertPolicy.State.*;
import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import io.github.gbalazsfalvi.slotkeeper.core.identity.Actor;
import io.github.gbalazsfalvi.slotkeeper.core.reservation.*;
import io.github.gbalazsfalvi.slotkeeper.core.workspace.Room;
import java.time.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class SlotAlertPolicyTest {
  private final Instant now = Instant.parse("2026-12-15T11:00:00Z");
  private final Instant start = now.plusSeconds(3600);
  private final Actor watcher = new Actor(UUID.randomUUID());
  private final Room room = new Room(UUID.randomUUID(), UUID.randomUUID(), "Oak", "Library", true);
  private final Reservation held =
      new Reservation(
          UUID.randomUUID(),
          room.workspaceId(),
          room.id(),
          UUID.randomUUID(),
          start,
          start.plusSeconds(1800),
          ReservationStatus.HELD,
          now,
          now.plusSeconds(120),
          null);

  @Test
  void onlyAnotherMembersLiveAssignmentCanBeWatched() {
    var slot = slot(held);
    assertEquals(held.id(), SlotAlertPolicy.requireTarget(watcher, slot, now));
    assertEquals(
        held.id(),
        SlotAlertPolicy.requireTarget(
            watcher, slot(held.confirm(now.plusSeconds(1))), now.plusSeconds(130)));
    assertThrows(
        RuleViolation.class,
        () -> SlotAlertPolicy.requireTarget(new Actor(held.ownerId()), slot, now));
    assertThrows(
        RuleViolation.class, () -> SlotAlertPolicy.requireTarget(watcher, slot(null), now));
    assertThrows(
        RuleViolation.class, () -> SlotAlertPolicy.requireTarget(watcher, slot, held.expiresAt()));
    assertThrows(
        RuleViolation.class,
        () -> SlotAlertPolicy.requireTarget(watcher, slot(held.cancel(now)), now));
    assertThrows(
        RuleViolation.class,
        () -> SlotAlertPolicy.requireTarget(watcher, slot(held.confirm(now)), start));
  }

  @Test
  void aReleaseIsNeverShownAsAvailableUntilDeliveredAndStillFree() {
    assertEquals(WATCHING, SlotAlertPolicy.state(false, SlotAlertPolicy.Occupancy.ORIGINAL));
    assertEquals(PENDING, SlotAlertPolicy.state(false, SlotAlertPolicy.Occupancy.FREE));
    assertEquals(OPEN, SlotAlertPolicy.state(true, SlotAlertPolicy.Occupancy.FREE));
    assertEquals(TAKEN, SlotAlertPolicy.state(true, SlotAlertPolicy.Occupancy.REPLACED));
    assertEquals(UNAVAILABLE, SlotAlertPolicy.state(true, SlotAlertPolicy.Occupancy.DISABLED));
  }

  private SlotSnapshot slot(Reservation assignment) {
    return new SlotSnapshot(UUID.randomUUID(), room, start, assignment);
  }
}
