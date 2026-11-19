package io.github.gbalazsfalvi.slotkeeper.measurement;

import java.util.List;

/**
 * The pinned historical synchronous handler has no detached issuer. Only complete exchanges can
 * acknowledge its work; cancellation, including a subsequently successful retry, is ambiguous.
 */
final class ResponseAcknowledgements {
  private ResponseAcknowledgements() {}

  static void require(List<BrowserActor> actors) throws UnresolvedServerWork {
    if (actors.stream().anyMatch(BrowserActor::hasUnacknowledgedExchange))
      throw new UnresolvedServerWork();
  }
}
