package io.github.gbalazsfalvi.slotkeeper.intelligence;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class DistributionTest {
  @Test
  void roleNeverDefaultsToACombinedProcess() {
    assertEquals(Worker.Role.WORKER, Worker.role("worker"));
    assertEquals(Worker.Role.PUBLISHER, Worker.role("publisher"));
    assertThrows(IllegalArgumentException.class, () -> Worker.role("api"));
  }

  @Test
  void bulkAcknowledgementsMustMatchBothIdsAndStatus() {
    assertThrows(IllegalStateException.class, () -> SearchIndex.outcome("a", "b", 201, false));
    assertThrows(IllegalStateException.class, () -> SearchIndex.outcome("a", "a", 400, true));
    assertFalse(SearchIndex.outcome("a", "a", 400, false));
    assertTrue(SearchIndex.outcome("a", "a", 200, false));
    assertThrows(IllegalStateException.class, () -> SearchIndex.outcome("a", "a", 429, false));
  }
}
