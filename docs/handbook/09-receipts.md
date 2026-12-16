# The response that never arrived

Alex’s create request commits. The connection closes before the response reaches the browser. At this point starting a different request would introduce a second business intent. The original key is the recovery handle.

![Receiver B can recover a committed reservation without a second issuer call.](figures/retry.svg)

## The retry contract

For hold creation and confirmation, scope the key by actor, workspace and operation. Keys contain 8 to 128 characters. The first must be alphanumeric. Remaining characters may also include a period, underscore, colon or hyphen. The same key with changed typed input produces `IDEMPOTENCY_CONFLICT`.

An exact receipt refers to the current reservation. Recovery rechecks authority and ownership. It cannot restore revoked access. The signed create path also looks again after a failed attempt because another receiver can commit during the issuer call.

## Three failures with different remedies

| What failed | What to do |
| --- | --- |
| HTTP response disappeared | Retain the same key and payload. After a reload inspect My bookings. |
| Issuer is down | Committed receipts remain recoverable. A new request has no fallback signer. |
| Booking transaction rolled back | No completed receipt survives. An earlier grant may still have consumed budget. |

Receipts are retained for 30 days and at least through slot end. Deduplication has a defined storage horizon.

---

[SignedHoldCreation.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/admission/SignedHoldCreation.java) · [IdempotencyScope.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/IdempotencyScope.java) · [RequestFingerprint.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/RequestFingerprint.java) · [SignedHoldCreationTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/admission/SignedHoldCreationTest.java)
