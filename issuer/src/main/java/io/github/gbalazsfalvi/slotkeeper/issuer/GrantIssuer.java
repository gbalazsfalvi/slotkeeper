package io.github.gbalazsfalvi.slotkeeper.issuer;

import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.security.PrivateKey;

/** Separates committed policy authority from fallible signing; failed signing never refunds. */
public final class GrantIssuer {
  private final GrantLedger ledger;
  private final PermitCodec codec;
  private final String keyId;
  private final PrivateKey key;
  private final WorkspaceCapacity capacity;

  /**
   * Installs immutable authority and two nonborrowable workspace positions.
   *
   * @param ledger durable approval policy
   * @param codec fixed permit profile
   * @param keyId configured key identity
   * @param key issuer-only signing key
   * @param capacity per-workspace process headroom
   */
  public GrantIssuer(
      GrantLedger ledger,
      PermitCodec codec,
      String keyId,
      PrivateKey key,
      WorkspaceCapacity capacity) {
    this.ledger = ledger;
    this.codec = codec;
    this.keyId = keyId;
    this.key = key;
    this.capacity = capacity;
  }

  /**
   * Reserves and then signs one intent, without queueing crypto work.
   *
   * @param request trusted receiver request
   * @return bounded compact JWS
   */
  @SuppressWarnings("try")
  public String issue(GrantRequest request) {
    try (var lease = capacity.tryEnter(request.intent().workspaceId())) {
      return codec.sign(ledger.reserve(request, keyId), key);
    }
  }
}
