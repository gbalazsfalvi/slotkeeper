package io.github.gbalazsfalvi.slotkeeper.measurement;

import static org.junit.jupiter.api.Assertions.*;

import java.util.*;
import org.junit.jupiter.api.Test;

/**
 * Fixed gates cannot turn a missing observation or an exact one-percent rejection rate into PASS.
 */
class BenchmarkGateTest {
  @Test
  void missingMeasurementsAreIncompleteRatherThanZeroCostOrZeroFalsePositives() {
    var gates = BenchmarkGates.evaluate(List.of(), List.of(2026111901L, 2026111902L, 2026111903L));
    assertFalse(gates.isEmpty());
    assertTrue(gates.stream().allMatch(g -> g.outcome() == Outcome.INCOMPLETE));
    assertEquals(Outcome.INCOMPLETE, BenchmarkGates.overall(List.of(), gates, false));
  }

  @Test
  void strictFalsePositiveAndInclusiveOverheadBoundariesStayAsFrozen() {
    assertEquals(Outcome.FAIL, BenchmarkGates.upper(.01, .01, true));
    assertEquals(Outcome.PASS, BenchmarkGates.upper(.009, .01, true));
    assertEquals(Outcome.PASS, BenchmarkGates.upper(150.0, 150, false));
    assertEquals(Outcome.FAIL, BenchmarkGates.upper(150.001, 150, false));
    assertEquals(Outcome.INCOMPLETE, BenchmarkGates.upper(null, 150, false));
  }

  @Test
  void sourceDriftCannotHideAnAlreadyObservedFailedGate() {
    var failed =
        new BenchmarkGates.GateObservation(
            BenchmarkGates.Gate.BENIGN_FALSE_POSITIVES,
            2026111901L,
            ComparisonArm.ML_DSA_65_BUDGET_ON,
            Outcome.FAIL,
            .1,
            .01);
    assertEquals(Outcome.FAIL, BenchmarkGates.overall(List.of(), List.of(failed), true));
    assertEquals(Outcome.INCOMPLETE, BenchmarkGates.overall(List.of(), List.of(), true));
  }
}
