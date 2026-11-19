package io.github.gbalazsfalvi.slotkeeper.admission;

/** A safe nonrefundable approval-budget rejection, independent from transport exception text. */
public final class AdmissionBackoff extends RuntimeException {
  private static final long serialVersionUID = 1L;

  /** Bounded decision-time hint retained during exception serialization. */
  private final int retryAfter;

  /**
   * Bounds an authenticated issuer's retry hint.
   *
   * @param retryAfter requested seconds
   */
  public AdmissionBackoff(int retryAfter) {
    super("ADMISSION_LIMITED");
    this.retryAfter = Math.clamp(retryAfter, 1, 600);
  }

  /**
   * Reads the safe hint; this does not schedule a retry or change its idempotency key.
   *
   * @return seconds in 1..600
   */
  public int retryAfter() {
    return retryAfter;
  }
}
