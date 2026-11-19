package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.*;

/** Complete catalog coverage is part of the result, rather than an assumed report prerequisite. */
public final class SecurityReport {
  private final String sourceSha256;
  private final List<CaseObservation> cases;

  /**
   * Pins evidence to an exact source manifest digest.
   *
   * @param sourceSha256 lowercase digest of source inputs
   * @param cases observed unique cases
   */
  public SecurityReport(String sourceSha256, List<CaseObservation> cases) {
    if (sourceSha256 == null || !sourceSha256.matches("[0-9a-f]{64}"))
      throw new IllegalArgumentException("An exact source digest is required.");
    this.sourceSha256 = sourceSha256;
    this.cases = List.copyOf(cases);
    if (this.cases.stream().map(CaseObservation::scenario).distinct().count() != this.cases.size())
      throw new IllegalArgumentException("A scenario can be recorded only once.");
  }

  /**
   * Reads the immutable source binding.
   *
   * @return source manifest digest
   */
  public String sourceSha256() {
    return sourceSha256;
  }

  /**
   * Reads only sanitized observations.
   *
   * @return immutable observed cases
   */
  public List<CaseObservation> cases() {
    return cases;
  }

  /**
   * Preserves failed/error states and refuses to infer success for missing coverage.
   *
   * @return aggregate observed state
   */
  public Outcome outcome() {
    if (cases.stream().anyMatch(c -> c.outcome() == Outcome.FAIL)) return Outcome.FAIL;
    if (cases.stream().anyMatch(c -> c.outcome() == Outcome.ERROR)) return Outcome.ERROR;
    if (cases.size() != SecurityCase.values().length
        || cases.stream().anyMatch(c -> c.outcome() == Outcome.INCOMPLETE))
      return Outcome.INCOMPLETE;
    return Outcome.PASS;
  }
}
