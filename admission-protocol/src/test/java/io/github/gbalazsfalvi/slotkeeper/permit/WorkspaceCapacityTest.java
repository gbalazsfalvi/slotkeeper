package io.github.gbalazsfalvi.slotkeeper.permit;

import static org.junit.jupiter.api.Assertions.*;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import java.util.*;
import org.junit.jupiter.api.Test;

/** A hot workspace cannot borrow the other fixture's reserved admission slot. */
class WorkspaceCapacityTest {
  @Test
  void reservesHeadroomAndNeverQueuesOrReleasesALeaseTwice() {
    UUID first = UUID.randomUUID(), second = UUID.randomUUID();
    WorkspaceCapacity capacity = new WorkspaceCapacity(Set.of(first, second));
    var firstLease = capacity.tryEnter(first);
    var secondLease = capacity.tryEnter(second);
    try {
      assertEquals(2, capacity.activeJobs());
      assertEquals(2, capacity.peakJobs());
      assertEquals(
          ProblemCode.RESOURCE_BUSY,
          assertThrows(RuleViolation.class, () -> capacity.tryEnter(first)).code());
      firstLease.close();
      firstLease.close();
      assertEquals(1, capacity.activeJobs());
      var replacement = capacity.tryEnter(first);
      replacement.close();
      assertEquals(
          ProblemCode.ADMISSION_REJECTED,
          assertThrows(RuleViolation.class, () -> capacity.tryEnter(UUID.randomUUID())).code());
    } finally {
      firstLease.close();
      secondLease.close();
    }
    assertEquals(0, capacity.activeJobs());
    assertEquals(2, capacity.peakJobs());
  }
}
