# Signed hold admission

Slotkeeper separates the authority to attempt a new hold from the transaction that
decides whether a slot is available. The normal booking application requires an
ML-DSA-65 permit for every fresh hold. Confirmation, cancellation and scoped reads
keep their existing authorization and business rules.

## Trust and data flow

1. The receiver authenticates the browser session, validates CSRF/body/rate limits
   and reads the actor's current workspace membership. The browser supplies only
   its existing room, slot and idempotency key fields.
2. An exact, currently authorized committed receipt returns immediately. This
   recovery path neither calls the issuer nor consumes another approval.
3. Otherwise, a fixed workspace position admits remote issuance and verification.
   Each process has two positions, one for each configured fixture workspace,
   without a waiting queue or borrowing the quiet workspace's position.
4. The separate issuer authenticates the receiver's exact TLS leaf certificate.
   It reserves immutable metadata and a nonrefundable charge in PostgreSQL before
   signing. Only the issuer receives the ML-DSA private key.
5. The receiver verifies the fixed JWS profile and exact server-derived intent
   outside booking locks. It then enters the existing transactional use case.
6. After the business row locks, the transaction reads fresh durable decision
   time, rechecks membership and requires `issuedAt <= time < expiresAt`.
   Redemption, reservation, slot assignment, receipt and event commit together.
   A unique `(issuer, nonce)` constraint prevents a second effect across replicas.

The transport deadline covers the complete response body, including a server that
flushes one byte and then stalls. Encoded permits are bounded to 8 KiB. Transport
work and admission/crypto work have independent fixed process limits.

## Permit profile

The compact JWS protected header contains exactly `alg`, `typ` and `kid`:

| Field | Required value |
| --- | --- |
| `alg` | `ML-DSA-65` |
| `typ` | `slotkeeper-hold-permit+jwt` |
| `kid` | A configured, locally trusted key identity |
| Payload profile | `slotkeeper.hold-admission.v1` |
| Operation | `CREATE_HOLD` |
| Signature context | Empty, as specified by RFC 9964 |
| Signature | 3,309 raw bytes |
| Lifetime | At most 30 integer decision seconds; expiry is exclusive |

The payload additionally binds the pinned issuer and audience, authenticated actor,
workspace, room, exact normalized UTC slot start, SHA-384 of the validated ASCII
idempotency key, integer issue/expiry times and a canonical 16-byte random nonce.
The nonce is generated with `SecureRandom`; UUID-v4's 122 random bits are not used
as a substitute for 128 random bits.

Parsing rejects duplicate/unknown fields, nonintegral or out-of-range numeric
dates, alternate profiles, noncanonical UUID/instant/base64url encodings, embedded
keys and key URLs, unknown key IDs and algorithm substitution. Token fields never
select the verifier implementation. Signing input is the exact ASCII compact-JWS
input; it is not reconstructed from a differently serialized payload.

A permit is signed, not encrypted. Its contents must never enter application logs,
screenshots, public reports or diagnostic dumps. A retry-key digest is an identity
binding, not a confidentiality guarantee for a predictable retry key.

## Nonrefundable policy and recovery

The product issuer allows three distinct approved intents per actor/workspace in
the rolling interval `(decisionTime - 600 seconds, decisionTime]`. There is no
long-window shared workspace allowance that one actor can consume for everyone.

An existing live intent recovers the same nonce, key, claim times and charge. A
changed body under the same actor/workspace/key digest is a conflict. A signing
failure, abandoned attempt, unavailable slot or canceled hold does not refund the
charge. This is deliberate: otherwise, hold/cancel churn could bypass the limit.

An expired same intent may renew once within its original ten-minute charge
window. Renewal keeps the nonce, key, intent and charge, changes issue/expiry
times, and cannot extend past the original window. A renewal racing a committed
booking can sign authority that is already spent; it cannot create another effect
or another debit. The receiver first tries the committed receipt in either case.

If issuance or a write loses a race, the receiver rechecks the exact authorized
receipt before returning the failure. Callers keep the same idempotency key after
an ambiguous response. A changed key is a new intent. There is no automatic
unbounded retry loop. Policy rejection is HTTP 429 with a bounded `Retry-After`
hint; expired authority is HTTP 409; unavailable dependencies fail closed as 503.

The browser keeps the key with the selected time in memory. An availability
refresh blocks a first submission while pending and clears an unsent selection
if the time is no longer offered. After a network or server error, the same
time may already be held by the caller. The grid still shows the returned
availability, and the summary allows an explicit retry with the original key
and body. Reselecting the same room, day or time keeps the pending intent.
Choosing a different room, day, time or workspace replaces it. After a page
reload, check **My bookings** for the authoritative result.

Redemption rows are protected for at least ten decision minutes after redemption.
A fixed, argument-free capability removes at most 200 eligible rows per minute,
with locked rows skipped. Issuer grants have a 24-decision-hour retention target,
well beyond their rolling/renewal window, and the same bounded batch cadence.
Cleanup lag can extend retention; it cannot shorten a live authority window. Neither
runtime role receives arbitrary deletion privileges on these tables. Guard rows
remain one per authorized actor/workspace. Large-scale archival, account lifecycle
and admission storage capacity need a separate deployment policy.

## Database and clock boundary

The issuer role has access only to its guard/grant ledger and the argument-free
`slotkeeper.observe_admission_time()` function. It cannot read/write reservations,
read the clock table directly, alter its value directly or migrate the schema.
The function has a pinned search path and no `PUBLIC` execution privilege.

Issuer clock observations commit on a separate autocommit connection and release
the singleton fence before signing. At most two issuer jobs use a six-connection
pool, leaving capacity for their independent clock observations. Booking clock
observations retain the existing independent, bounded connection capability.

The shared durable clock never regresses. It is a decision timeline, not a physical
elapsed-time guarantee during wall-clock faults: if the host clock moves backward,
the fence can remain stationary until physical time catches up. Reports must label
owner-advanced fixture decision time separately from physical latency measurements.
No test or launcher changes the host/container operating-system clock.

## TLS, keys and replacement

Service transport uses TLS 1.3 with classical EC transport identities. This milestone
adds post-quantum application signatures; it does **not** claim post-quantum TLS,
hybrid encryption or confidentiality against future quantum decryption.

This also limits the end-to-end authentication claim. If classical service
authentication is defeated, an attacker impersonating a trusted receiver can ask
the genuine issuer for genuine ML-DSA permits. A strong application signature does
not repair a compromised issuance/delegation channel. Post-quantum service
authentication is a separate migration concern, outside this local milestone.

The receiver applies normal JSSE chain/hostname verification and an additional
exact leaf pin. The issuer's required client-certificate handshake is followed by
exact receiver pins. The health identity can check liveness but cannot issue grants.
Browser headers never assert a service identity. Trust/key configuration is fixed
for a process lifetime; private signing material is not present in a receiver.

Key removal is an operational cutover, not instantaneous online revocation:
stop issuance and new writes, drain **all** receivers, replace fixed trust/key
material, restart every receiver and issuer, then resume writes. An old receiver
left running still trusts its old configuration. Rehearsal must demonstrate both
the successful cutover and this residual operational requirement.

## Scope of the security result

ML-DSA authenticates the issuer's authority. The durable policy bounds approved
intent churn; redemption and idempotency prevent duplicate effects. Existing
session, CSRF, scope, quota, body and raw-attempt controls remain active.

These controls are not a bot classifier, account attestation system, proof of a
human user or a universal abuse detector. Many legitimate accounts can still
consume shared inventory. A compromised trusted receiver has delegated issuer
access. Network/TLS ingress saturation precedes workspace crypto admission and
needs infrastructure-level controls in a real deployment.

The official RFC 9964 verification vector and BC/SUN provider interoperability
checks are conformance evidence, not FIPS validation or a security certification.
