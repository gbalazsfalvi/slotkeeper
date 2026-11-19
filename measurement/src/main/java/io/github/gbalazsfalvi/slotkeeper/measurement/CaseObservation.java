package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;

/**
 * Sanitized fixed-schema evidence, never an exception/runtime-object dump.
 *
 * @param scenario fixed scenario identity
 * @param outcome observed result
 * @param observations numeric allowlisted observations
 */
public record CaseObservation(
    SecurityCase scenario, Outcome outcome, Map<Observation, Long> observations) {
  /**
   * Requires actual numeric observations for a successful case.
   *
   * @param scenario fixed scenario identity
   * @param outcome observed result
   * @param observations public numeric allowlist
   */
  public CaseObservation {
    Objects.requireNonNull(scenario);
    Objects.requireNonNull(outcome);
    observations = Map.copyOf(observations);
    if (outcome == Outcome.PASS && observations.isEmpty())
      throw new IllegalArgumentException("A successful case needs observed evidence.");
    if (observations.values().stream().anyMatch(value -> value < 0 || value > 1_000_000_000_000L))
      throw new IllegalArgumentException("Observation outside the public numeric schema.");
  }
}
