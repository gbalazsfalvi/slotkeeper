package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent;
import java.util.Objects;

/**
 * Server-to-server request; never accepted directly from a browser.
 *
 * @param intent authenticated, authorized booking intent
 * @param allowRenewal whether an expired same-intent grant may use its single renewal
 */
public record GrantRequest(HoldIntent intent, boolean allowRenewal) {
  /**
   * Requires a complete typed intent.
   *
   * @param intent trusted intent
   * @param allowRenewal bounded renewal permission
   */
  public GrantRequest {
    Objects.requireNonNull(intent);
  }
}
