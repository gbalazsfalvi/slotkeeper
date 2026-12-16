package io.github.gbalazsfalvi.slotkeeper.analytics;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

class BehaviourTest {
  private Event event(long t, String kind, String reservation) {
    return new Event(t, kind, reservation, "room", "slot", 1);
  }

  @Test
  void noFutureOrActiveOutcomes() {
    var events =
        List.of(
            event(10, "HOLD_CREATED", "a"),
            event(130, "EXPIRED", "a"),
            event(20, "HOLD_CREATED", "b"),
            event(30, "CONFIRMED", "b"),
            event(40, "CANCELLED", "b"));
    var f = Behaviour.window(events, 60, 600);
    assertEquals(2, f.holds());
    assertEquals(1, f.confirmed());
    assertEquals(0, f.expired());
    assertEquals(1, f.cancelled());
    assertEquals(1, f.repeats());
    assertEquals(1, Behaviour.window(events, 130, 600).expired());
    assertEquals(0, Behaviour.window(events, 620, 600).holds());
  }

  @Test
  void noAccusationForContentionOrOneAbandonment() {
    var x = new Features(1, 1, 0, 0, 0, 1, 60, 0, 0);
    assertTrue(Behaviour.rules(x) < 70);
    assertTrue(Behaviour.fuzzy(x).score() < 70);
  }

  @Test
  void repeatPatternsAreVisibleAndBounded() {
    var x = new Features(8, 7, 0, 1, 5, 2, 3, 200, 30);
    assertTrue(Behaviour.rules(x) >= 70);
    assertTrue(Behaviour.fuzzy(x).score() >= 70);
    assertTrue(Behaviour.fuzzy(x).score() <= 100);
  }
}
