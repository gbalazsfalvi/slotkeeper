package io.github.gbalazsfalvi.slotkeeper.issuer;

/** Fixed product policy; alternative implementations belong only to the measurement artifact. */
@FunctionalInterface
public interface ApprovalBudget {
  /**
   * Decides whether another distinct intent may be charged.
   *
   * @param recentChargedIntents grants in the exclusive rolling window
   * @return whether one new intent is allowed
   */
  boolean allows(int recentChargedIntents);

  /**
   * Supplies the product's nonrefundable three-intent policy.
   *
   * @return fixed three-per-ten-minute policy
   */
  static ApprovalBudget standard() {
    return count -> count < 3;
  }
}
