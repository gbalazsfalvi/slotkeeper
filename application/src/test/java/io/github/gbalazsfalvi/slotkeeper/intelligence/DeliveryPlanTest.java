package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DeliveryPlanTest {
  @Test
  void transientFailuresHaveABoundedSchedule() {
    assertEquals(1000, DeliveryPlan.delay(1));
    assertEquals(2000, DeliveryPlan.delay(2));
    assertEquals(4000, DeliveryPlan.delay(3));
    assertThrows(IllegalArgumentException.class, () -> DeliveryPlan.delay(4));
  }

  @Test
  void groupsDoNotShareRoutingOrDeadLetters() {
    assertNotEquals(DeliveryPlan.SEARCH.group(), DeliveryPlan.RISK.group());
    assertNotEquals(DeliveryPlan.SEARCH.retry(), DeliveryPlan.RISK.retry());
    assertNotEquals(DeliveryPlan.SEARCH.dead(), DeliveryPlan.RISK.dead());
  }
}
