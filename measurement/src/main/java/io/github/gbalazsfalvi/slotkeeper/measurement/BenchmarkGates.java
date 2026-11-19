package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;

/** Every seed is evaluated against the precommitted gates; absent values are never zero. */
final class BenchmarkGates {
  private BenchmarkGates() {}

  enum Gate {
    ATOMIC_EFFECTS,
    BENIGN_FALSE_POSITIVES,
    QUIET_WORKSPACE_HEADROOM,
    EXPIRY_OCCUPANCY_REDUCTION,
    ML_DSA_LATENCY_OVERHEAD
  }

  record GateObservation(
      Gate gate,
      long seed,
      ComparisonArm arm,
      Outcome outcome,
      Double observed,
      double threshold) {}

  static List<GateObservation> evaluate(List<ArmRun> runs, List<Long> seeds) {
    var gates = new ArrayList<GateObservation>();
    for (long seed : seeds) {
      for (var arm : ComparisonArm.values()) {
        ArmRun run = find(runs, seed, arm);
        Double violations = null, fpr = null, headroom = null;
        if (run != null && run.complete()) {
          long total =
              run.physical().values().stream()
                      .mapToLong(LoadDriver.PhysicalResult::invariantViolations)
                      .sum()
                  + run.logical().expiry().invariantViolations()
                  + run.logical().cancellation().invariantViolations()
                  + run.logical().competingSlots().invariantViolations()
                  + run.logical().manyValidActors().invariantViolations();
          violations = (double) total;
          var benign = run.physical().get("benign").summaries().get("legitimate");
          if (benign.offered() == 200 && benign.eligible() == 200) fpr = benign.falsePositiveRate();
          var control = run.physical().get("quiet-control").summaries().get("legitimate");
          var stressed = run.physical().get("quiet-stressed").summaries().get("legitimate");
          if (control.offered() == 100
              && stressed.offered() == 100
              && control.eligible() == 100
              && stressed.eligible() == 100
              && control.successes() > 0)
            headroom = (double) stressed.successes() / control.successes();
        }
        gates.add(
            new GateObservation(
                Gate.ATOMIC_EFFECTS, seed, arm, upper(violations, 0, false), violations, 0));
        gates.add(
            new GateObservation(
                Gate.BENIGN_FALSE_POSITIVES, seed, arm, upper(fpr, .01, true), fpr, .01));
        gates.add(
            new GateObservation(
                Gate.QUIET_WORKSPACE_HEADROOM, seed, arm, lower(headroom, .95), headroom, .95));
      }
      ArmRun baseline = find(runs, seed, ComparisonArm.V1_BASELINE),
          production = find(runs, seed, ComparisonArm.ML_DSA_65_BUDGET_ON);
      Double reduction = null;
      if (baseline != null
          && production != null
          && baseline.complete()
          && production.complete()
          && baseline.logical().expiry().observedUnconfirmedSlotMinutes() > 0)
        reduction =
            1
                - production.logical().expiry().observedUnconfirmedSlotMinutes()
                    / baseline.logical().expiry().observedUnconfirmedSlotMinutes();
      gates.add(
          new GateObservation(
              Gate.EXPIRY_OCCUPANCY_REDUCTION,
              seed,
              ComparisonArm.ML_DSA_65_BUDGET_ON,
              lower(reduction, .5),
              reduction,
              .5));
      for (boolean budget : List.of(false, true)) {
        var ml = budget ? ComparisonArm.ML_DSA_65_BUDGET_ON : ComparisonArm.ML_DSA_65_BUDGET_OFF;
        var ed = budget ? ComparisonArm.ED25519_BUDGET_ON : ComparisonArm.ED25519_BUDGET_OFF;
        ArmRun pqc = find(runs, seed, ml), classical = find(runs, seed, ed);
        Double overhead = null;
        if (pqc != null && classical != null && pqc.complete() && classical.complete()) {
          Double one = pqc.physical().get("benign").summaries().get("legitimate").p95Millis(),
              two = classical.physical().get("benign").summaries().get("legitimate").p95Millis();
          if (one != null && two != null) overhead = one - two;
        }
        gates.add(
            new GateObservation(
                Gate.ML_DSA_LATENCY_OVERHEAD,
                seed,
                ml,
                upper(overhead, 150, false),
                overhead,
                150));
      }
    }
    return List.copyOf(gates);
  }

  static Outcome upper(Double value, double threshold, boolean strict) {
    if (value == null || !Double.isFinite(value)) return Outcome.INCOMPLETE;
    return (strict ? value < threshold : value <= threshold) ? Outcome.PASS : Outcome.FAIL;
  }

  private static Outcome lower(Double value, double threshold) {
    if (value == null || !Double.isFinite(value)) return Outcome.INCOMPLETE;
    return value >= threshold ? Outcome.PASS : Outcome.FAIL;
  }

  static Outcome overall(List<ArmRun> runs, List<GateObservation> gates, boolean sourceChanged) {
    if (gates.stream().anyMatch(g -> g.outcome() == Outcome.FAIL)) return Outcome.FAIL;
    if (runs.stream().anyMatch(run -> run.execution() == Outcome.ERROR)) return Outcome.ERROR;
    if (sourceChanged
        || gates.isEmpty()
        || gates.stream().anyMatch(g -> g.outcome() != Outcome.PASS)) return Outcome.INCOMPLETE;
    return Outcome.PASS;
  }

  private static ArmRun find(List<ArmRun> runs, long seed, ComparisonArm arm) {
    return runs.stream()
        .filter(run -> run.seed() == seed && run.arm() == arm)
        .findFirst()
        .orElse(null);
  }
}
