package io.github.gbalazsfalvi.slotkeeper.permit;

import java.util.function.Supplier;

/** Optional bounded work observations; no request, subject, envelope or credential is recorded. */
public interface AdmissionTelemetry {
  /** Fixed work categories, independent from untrusted request labels. */
  enum Stage {
    /** Durable approval accounting. */
    LEDGER,
    /** Signed-envelope construction. */
    SIGN,
    /** Complete mutually authenticated issuer call. */
    ISSUER_CALL,
    /** Strict envelope validation and cryptographic verification. */
    VERIFY,
    /** Transactional booking decision and redemption. */
    BOOKING
  }

  /**
   * Observes work without changing its result or exception semantics.
   *
   * @param stage fixed operation category
   * @param work original operation
   * @param <T> returned value type
   * @return the original result
   */
  <T> T measure(Stage stage, Supplier<T> work);

  /**
   * Records only an encoded-envelope length, never the envelope itself.
   *
   * @param bytes bounded ASCII envelope bytes
   */
  default void encodedPermitBytes(int bytes) {}

  /**
   * Supplies a product default without a metrics backend or comparison setting.
   *
   * @return a direct invocation that preserves original behavior
   */
  static AdmissionTelemetry none() {
    return new AdmissionTelemetry() {
      @Override
      public <T> T measure(Stage stage, Supplier<T> work) {
        return work.get();
      }
    };
  }
}
