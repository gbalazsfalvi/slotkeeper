package io.github.gbalazsfalvi.slotkeeper.core.admission;

import io.github.gbalazsfalvi.slotkeeper.core.*;
import java.time.*;
import java.util.*;

/**
 * Verified issuer authority; the transaction still checks intent, live time and durable redemption.
 *
 * @param issuer pinned issuer identity
 * @param keyId locally configured signing-key identity
 * @param nonce canonical base64url encoding of 128 random bits
 * @param intent immutable authorized business intent
 * @param issuedAt integer epoch second on the shared decision timeline
 * @param expiresAt exclusive integer decision-time deadline
 */
public record HoldPermit(
    String issuer, String keyId, String nonce, HoldIntent intent, long issuedAt, long expiresAt) {
  /**
   * Rejects structurally impossible authority and unbounded lifetimes.
   *
   * @param issuer pinned issuer identity
   * @param keyId configured signing-key identity
   * @param nonce canonical 128-bit nonce
   * @param intent immutable hold intent
   * @param issuedAt integer issue second
   * @param expiresAt exclusive expiry second
   */
  public HoldPermit {
    Objects.requireNonNull(intent);
    if (issuer == null
        || issuer.isBlank()
        || issuer.length() > 256
        || keyId == null
        || !keyId.matches("[A-Za-z0-9._-]{1,64}")
        || nonce == null
        || !nonce.matches("[A-Za-z0-9_-]{22}")
        || issuedAt < 0
        || expiresAt <= issuedAt
        || expiresAt - issuedAt > 30)
      throw new IllegalArgumentException("Invalid hold authority metadata.");
    byte[] bytes = Base64.getUrlDecoder().decode(nonce);
    if (bytes.length != 16
        || !Base64.getUrlEncoder().withoutPadding().encodeToString(bytes).equals(nonce))
      throw new IllegalArgumentException("A canonical 128-bit nonce is required.");
    try {
      Instant.ofEpochSecond(expiresAt);
    } catch (DateTimeException invalid) {
      throw new IllegalArgumentException("The decision deadline is outside the supported range.");
    }
  }

  /**
   * Matches already verified authority against a fresh server-derived request.
   *
   * @param expected current authenticated typed intent
   * @throws RuleViolation when any binding differs
   */
  public void requireMatches(HoldIntent expected) {
    if (!intent.equals(expected)) throw new RuleViolation(ProblemCode.ADMISSION_REJECTED);
  }

  /**
   * Checks time after all relevant booking locks; equality at expiry is excluded.
   *
   * @param now durable database decision time
   * @throws RuleViolation for future issuance or an elapsed grant
   */
  public void requireLiveAt(Instant now) {
    if (now.isBefore(Instant.ofEpochSecond(issuedAt)))
      throw new RuleViolation(ProblemCode.ADMISSION_REJECTED);
    if (!now.isBefore(Instant.ofEpochSecond(expiresAt)))
      throw new RuleViolation(ProblemCode.ADMISSION_EXPIRED);
  }
}
