package io.github.gbalazsfalvi.slotkeeper.measurement;

/** Fixed public scenario catalog; report producers cannot inject runtime text into titles. */
public enum SecurityCase {
  /** The observed verification command completed successfully. */
  VERIFICATION_RUN("Verification execution"),
  /** Closed canonical JWS profile and request binding. */
  STRICT_PROFILE("Strict signed profile"),
  /** Official independent verification example. */
  PROVIDER_VECTOR("Official ML-DSA-65 vector"),
  /** Durable actor-scoped nonrefundable policy. */
  ISSUANCE_POLICY("Durable approval policy"),
  /** Exact mutually authenticated caller/service identity. */
  SERVICE_IDENTITY("Pinned service identities"),
  /** Expiry is tested after an observed SQL lock wait. */
  POST_LOCK_EXPIRY("Expiry after business locks"),
  /** One nonce creates at most one atomic effect. */
  ATOMIC_REDEMPTION("Single redemption and atomic rollback"),
  /** Current authority still governs exact committed receipt recovery. */
  OUTAGE_RECEIPT("Receipt recovery during issuer outage"),
  /** Cancellation does not refund approval. */
  NONREFUNDABLE_BUDGET("Nonrefundable HTTP policy"),
  /** Renewal and fallible signing preserve immutable charge/nonce identity. */
  RENEWAL_RACE("Concurrent renewal and signing failure"),
  /** One hundred actual verified admissions precede two-process SQL contention. */
  ADMITTED_CONTENTION("One hundred admitted intents across two JVMs"),
  /** A shared verified grant races across independent receiver processes. */
  REPLICA_REPLAY("Same grant across receiver JVMs"),
  /** Stopped/drained process replacement changes fixed trust. */
  TRUST_CUTOVER("Stopped and drained trust replacement"),
  /** Cleanup cannot shorten the protected replay/renewal horizon. */
  RETENTION_WINDOW("Protected replay horizon"),
  /** Historical unsigned commits remain recoverable without a new write. */
  LEGACY_RECEIPT("Historical receipt compatibility");
  private final String title;

  SecurityCase(String title) {
    this.title = title;
  }

  /**
   * Reads a static source-controlled English label.
   *
   * @return scenario title without runtime data
   */
  public String title() {
    return title;
  }
}
