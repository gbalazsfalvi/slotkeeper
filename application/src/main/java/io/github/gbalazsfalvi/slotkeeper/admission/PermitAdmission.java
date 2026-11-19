package io.github.gbalazsfalvi.slotkeeper.admission;

import io.github.gbalazsfalvi.slotkeeper.core.admission.*;
import io.github.gbalazsfalvi.slotkeeper.permit.*;
import java.security.PublicKey;
import java.util.Map;

/** Bounded remote issuance and signature verification, always outside booking locks. */
public final class PermitAdmission {
  private final IssuerGateway issuer;
  private final PermitCodec codec;
  private final Map<String, PublicKey> keys;
  private final WorkspaceCapacity capacity;

  /**
   * Pins authority and nonborrowable workspace headroom for this process's lifetime.
   *
   * @param issuer authenticated transport capability
   * @param codec fixed algorithm/profile
   * @param keys configured key identities, never supplied by a token
   * @param capacity two workspace positions, no queue
   */
  public PermitAdmission(
      IssuerGateway issuer,
      PermitCodec codec,
      Map<String, PublicKey> keys,
      WorkspaceCapacity capacity) {
    this.issuer = issuer;
    this.codec = codec;
    this.keys = Map.copyOf(keys);
    this.capacity = capacity;
  }

  /**
   * Obtains verified authority for an already authorized server intent.
   *
   * @param intent current session-derived intent
   * @return typed signature-verified authority; transaction must recheck its time and redemption
   */
  @SuppressWarnings("try")
  public HoldPermit admit(HoldIntent intent) {
    try (var lease = capacity.tryEnter(intent.workspaceId())) {
      return codec.verify(issuer.issue(intent), intent, keys);
    }
  }

  /**
   * Observes process work without exposing request data.
   *
   * @return current admission/crypto jobs
   */
  public int activeJobs() {
    return capacity.activeJobs();
  }
}
