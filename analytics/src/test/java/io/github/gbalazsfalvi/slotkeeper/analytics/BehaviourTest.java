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
  void chronologicalFeaturesIgnoreRepeatedTransitionsAndOutOfWindowHolds() {
    var events =
        List.of(
            event(90, "HOLD_CREATED", "third"),
            event(78, "CANCELLED", "second"),
            event(4, "HOLD_CREATED", "old"),
            event(68, "EXPIRED", "old"),
            event(50, "HOLD_CREATED", "second"),
            event(50, "HOLD_CREATED", "second"),
            event(10, "HOLD_CREATED", "first"),
            event(78, "CANCELLED", "second"),
            new Event(60, "ADMISSION_LIMITED", "", "", "", 5));
    var features = Behaviour.window(events, 100, 95);
    assertEquals(new Features(3, 0, 0, 1, 2, 1, 5, 40, 0), features);
    assertEquals(features, Behaviour.window(events.reversed(), 100, 95));
  }

  @Test
  void modelInputsAndExplanationsMatchThePublishedExample() {
    var f = new Features(7, 4, 0, 3, 6, 1, 0, 225, 0);
    assertArrayEquals(new double[] {7, 4, 0, 3, 6, 1, 0, 225, 0}, f.vector());
    assertEquals(100, Behaviour.rules(f));
    var inference = Behaviour.fuzzy(f);
    assertEquals(88, inference.score(), 0.00001);
    assertEquals(0.5, inference.weights().get("churn"));
  }

  @Test
  void movingFromTenMinutesToOneDayOnlyAdmitsEarlierObservations() {
    var events =
        List.of(
            event(1, "HOLD_CREATED", "a"),
            event(2000, "HOLD_CREATED", "b"),
            event(4000, "HOLD_CREATED", "c"),
            event(4001, "HOLD_CREATED", "future"));
    assertEquals(1, Behaviour.window(events, 4000, 600).holds());
    assertEquals(2, Behaviour.window(events, 4000, 3600).holds());
    assertEquals(3, Behaviour.window(events, 4000, 86400).holds());
    assertThrows(
        IllegalArgumentException.class,
        () -> Behaviour.window(List.of(event(4000, "OTHER", "x")), 4000, 600));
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
