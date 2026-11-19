package io.github.gbalazsfalvi.slotkeeper.admission;

import io.github.gbalazsfalvi.slotkeeper.core.admission.HoldIntent;

/** Transport capability available only after server-side session and workspace authorization. */
@FunctionalInterface
public interface IssuerGateway {
  /**
   * Obtains an exact immutable intent's authority from the pinned issuer.
   *
   * @param intent authorized typed request
   * @return bounded compact JWS
   */
  String issue(HoldIntent intent);
}
