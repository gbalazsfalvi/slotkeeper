package io.github.gbalazsfalvi.slotkeeper.measurement;

/** Observed evidence states; missing prerequisites are never successful checks. */
public enum Outcome {
  /** Every required observed check succeeded. */
  PASS,
  /** An observed assertion or invariant failed. */
  FAIL,
  /** Infrastructure or execution failed. */
  ERROR,
  /** Required observations are absent. */
  INCOMPLETE
}
