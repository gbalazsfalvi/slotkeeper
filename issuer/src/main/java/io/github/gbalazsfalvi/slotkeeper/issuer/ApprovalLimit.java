package io.github.gbalazsfalvi.slotkeeper.issuer;

/** Bounded retry metadata; never contains an actor, key, token or database message. */
public final class ApprovalLimit extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Bounded decision-time retry hint retained by exception serialization. */
  private final int retryAfter;

  /**
   * Creates a safe policy rejection.
   *
   * @param retryAfter decision seconds until an existing charge leaves the rolling window
   */
  public ApprovalLimit(int retryAfter) {
    super("ADMISSION_LIMITED");
    this.retryAfter = Math.clamp(retryAfter, 1, 600);
  }

  /**
   * Exposes a bounded hint; physical clock faults can delay a decision-time window.
   *
   * @return seconds in the inclusive range 1..600
   */
  public int retryAfter() {
    return retryAfter;
  }
}
