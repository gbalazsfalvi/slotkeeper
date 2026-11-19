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
  private final AdmissionTelemetry telemetry;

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
    this(ledger, codec, keyId, key, capacity, AdmissionTelemetry.none());
  }

  /**
   * Wires the same fixed policy with optional numeric work observations.
   *
   * @param ledger durable approval policy
   * @param codec fixed permit profile
   * @param keyId configured key identity
   * @param key issuer-only signing key
   * @param capacity nonborrowable workspace headroom
   * @param telemetry bounded numeric observations
   */
  public GrantIssuer(
      GrantLedger ledger,
      PermitCodec codec,
      String keyId,
      PrivateKey key,
      WorkspaceCapacity capacity,
      AdmissionTelemetry telemetry) {
    this.telemetry = java.util.Objects.requireNonNull(telemetry);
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
      var permit =
          telemetry.measure(AdmissionTelemetry.Stage.LEDGER, () -> ledger.reserve(request, keyId));
      String encoded =
          telemetry.measure(AdmissionTelemetry.Stage.SIGN, () -> codec.sign(permit, key));
      telemetry.encodedPermitBytes(encoded.length());
      return encoded;
    }
  }
}
