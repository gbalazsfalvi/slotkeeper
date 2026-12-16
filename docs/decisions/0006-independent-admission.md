# 0006 · Separate permission to try from the booking decision

**Status** Accepted, recorded retrospectively for the local signed runtime in December 2026.

## Problem

The last-slot lock protects capacity. It says nothing about how many distinct attempts a member should be able to obtain. The system needs a durable approval allowance shared across receivers, while keeping an ambiguous retry recoverable after a network failure.

## Options considered in this review

| Boundary | Benefit | Cost |
| --- | --- | --- |
| Charge inside the final booking transaction | One atomic commit | A contested or rolled-back request can leave the attempt allowance untouched. |
| Issue per request inside each receiver | No issuer round trip | Each receiver would hold signing authority. Approval state would still need coordination. |
| Separate issuer and redemption | Explicit key custody and durable charge before the decision | A charged attempt can fail. Fresh work depends on another process. |

## Decision

Use an authenticated issuer connection and a fixed ML-DSA-65 permit for fresh creation. Before asking the issuer, resolve any matching committed receipt under current authority. After a successful grant, verify the signature outside booking locks. Inside the booking transaction require matching scope, live time and unique redemption. Recovery of an existing result may bypass fresh signing, never membership and ownership checks.

## Testable consequences

- An issuer outage prevents fresh holds while a committed authorised receipt can still be recovered.
- A rollback after issuance leaves no booking effect and does not refund the charge.
- A repeated nonce cannot confer a second committed reservation.

See the [permit sequence](../handbook/10-permits.md), [trust boundary](../ADMISSION.md) and [fenced comparison](../evidence/pqc-admission-fenced/README.md). The historical comparison failed. Revisit the grant policy if occupied-slot traffic causes unacceptable denials of legitimate free slots. Revisit the trust distribution before introducing live rotation or an external key service.
