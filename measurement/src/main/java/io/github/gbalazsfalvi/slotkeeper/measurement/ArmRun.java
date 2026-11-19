package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.Map;

/** Sanitized completed or partial arm; fixture failures retain prior observed workloads. */
record ArmRun(
    long seed,
    ComparisonArm arm,
    Outcome execution,
    Failure failure,
    Map<String, LoadDriver.PhysicalResult> physical,
    LogicalStudies.LogicalResult logical) {
  enum Failure {
    NONE,
    PREREQUISITE,
    EXECUTION,
    INTERRUPTED,
    SERVER_DRAIN
  }

  ArmRun {
    physical = Map.copyOf(physical);
  }

  boolean complete() {
    return execution == Outcome.PASS
        && physical.keySet().equals(java.util.Set.of("benign", "quiet-control", "quiet-stressed"))
        && logical != null;
  }
}
