package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.core.RuleViolation;
import org.junit.jupiter.api.Test;

class DecisionTest {
  @Test
  void cannotSkipReviewOrReopen() {
    assertEquals("IN_REVIEW", new Decision(0, "START").target());
    assertEquals("CLOSED", new Decision(1, "EXPECTED").target());
    assertThrows(RuleViolation.class, () -> new Decision(0, "EXPECTED").target());
    assertThrows(RuleViolation.class, () -> new Decision(1, "START").target());
    assertThrows(RuleViolation.class, () -> new Decision(2, "SUSPICIOUS").target());
  }
}
