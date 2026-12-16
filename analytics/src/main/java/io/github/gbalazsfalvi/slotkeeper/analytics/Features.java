package io.github.gbalazsfalvi.slotkeeper.analytics;

/**
 * Trailing hold cohort. Confirmed and cancelled sets may overlap.
 *
 * @param holds distinct holds
 * @param expired unconfirmed expiries
 * @param confirmed confirmed holds
 * @param cancelled cancellations
 * @param repeats repeated selections of the same slot
 * @param rooms distinct rooms
 * @param rejected known rejected attempts
 * @param meanGap mean inter-hold seconds
 * @param deviation population standard deviation of gaps
 */
public record Features(
    int holds,
    int expired,
    int confirmed,
    int cancelled,
    int repeats,
    int rooms,
    int rejected,
    double meanGap,
    double deviation) {
  /**
   * Flatten a cohort for inference.
   *
   * @return stable model input order for live and offline use
   */
  public double[] vector() {
    return new double[] {
      holds, expired, confirmed, cancelled, repeats, rooms, rejected, meanGap, deviation
    };
  }
}
