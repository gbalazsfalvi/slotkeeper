package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.core.admission.HoldPermit;

/** Durable reservation of signing authority, committed before cryptographic work starts. */
@FunctionalInterface
public interface GrantLedger {
  /**
   * Charges or recovers the exact intent; failures after this call cannot refund it.
   *
   * @param request validated service intent
   * @param keyId fixed configured signing key
   * @return committed immutable signing metadata
   */
  HoldPermit reserve(GrantRequest request, String keyId);
}
