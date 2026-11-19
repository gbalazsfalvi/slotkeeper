# Slotkeeper PQC Admission Implementation Plan

> **For agentic workers:** Use superpowers:executing-plans for continuous native execution, with one fresh whole-branch review at the end. Steps use checkbox syntax for tracking.

**Goal:** Deliver the approved local signed-hold milestone, a separate issuer, durable one-use redemption and reproducible abuse/performance evidence.

**Architecture:** Keep booking decisions in the framework-free core. Add an `admission-protocol` library and independent `issuer` process; the booking app obtains and verifies grants before taking booking locks, then redeems a nonce atomically with the hold. An isolated `measurement` artifact owns comparison-only algorithms/policies and synthetic experiments; neither normal product artifact depends on it.

**Tech stack:** Java 21, existing pinned Spring Boot/PostgreSQL/Bouncy Castle/Jackson versions, compact JWS, mutually authenticated TLS, Docker Compose, existing React UI and native launchers.

**Spec:** [Approved signed hold design](../specs/2026-11-18-slotkeeper-pqc-admission-design.md). The owner's 19 November implementation request approves that contract. Work and Git commits remain local; no push, release or portfolio deployment.

**Verified result:** All seven tasks are implemented. The one fresh final review's Important server-completion finding was corrected with failing regressions followed by 207 passing Java results, 18 React tests, 15 security categories and eight browser journeys. The [final evidence](../../evidence/pqc-admission-fenced/README.md) explicitly assembles fourteen completed arms and one preregistered, time-separated prerequisite-only recovery. All fifteen observations are available; 49 comparison gates pass and five fail. Original errors and pre-fence observations remain preserved. [Review and deferred minor](../../PQC_REVIEW.md) and [all execution decisions/costs](../../DELIVERY.md#execution-decisions-and-their-costs) form the durable completion record.

**Local integration:** Local `main` and the normal 4190 runtime include the milestone. The [canonical adoption proof](../../evidence/pqc-admission-local-adoption/README.md) observed the existing-volume upgrade, preserved history/credentials, isolated issuer rights/key mounts and an actual cross-receiver signed receipt. Exact LF-checkout input bytes are recorded separately from the historical measured working bytes. No remote publication occurred.

## Global constraints

- Normal fresh holds require `ML-DSA-65`; the browser retains its current session, CSRF, body and idempotency contract. No browser token field or algorithm switch.
- Fixed protected `typ=slotkeeper-hold-permit+jwt`, profile `slotkeeper.hold-admission.v1`, issuer/audience/key configuration, empty ML-DSA context; reject duplicate/unknown JSON fields, noncanonical base64url and untrusted key headers. Encoded permit at most 8 KiB.
- Bind actor, workspace, operation, room, exact normalized slot, SHA-384 of the validated key, integer `iat/exp`, and 128 random nonce bits. Validity is at most 30 decision seconds.
- Three distinct approvals per actor/workspace in rolling ten decision minutes; one expired-intent renewal within the original window retains its charge, nonce, intent and key. Later business failures and cancellations do not refund charges.
- At most two admission/crypto jobs per process, one reserved per fixture workspace, zero-length wait queue, two-second total issuer call deadline. Preserve all existing booking/body/rate/password/session controls.
- Current authority and strict `decisionTime < exp` are checked after booking locks. Redemption, hold, receipt and event commit together. Exact authorized receipts can replay during issuer outage or after grant expiry.
- Issuer credentials access only its ledger plus an argument-free decision-clock capability. Private signing material is mounted only into the issuer. Transport callers are mutually authenticated and pinned. Trust changes use a stopped/drained writer cutover.
- Append migrations; preserve original tags, v0.1 evidence and unrelated workloads. English code, meaningful Javadoc, constructor injection, real PostgreSQL tests, strict dependency verification and honest report outcomes.

## Review focus

1. A grant expires during a row-lock wait: Task 3 must prove no redemption or late hold commits.
2. The response is lost after commit, then issuance fails or membership changes: Task 3 pins authorized receipt recovery and revoked-scope rejection.
3. Issuance/renewal races signing failure, another issuer caller or a committed booking: Tasks 2/5 pin one charge, immutable intent and one redemption.
4. An authenticated caller drains another workspace's compute or supplies a slow/oversized response: Tasks 1/3/6 pin bounded input, full-body deadlines and reserved headroom.
5. A burst is rejected before SQL, or a synthetic clock is advanced: Tasks 5/6 report actual admissions and clock mode separately from physical performance.

## File and interface map

- `core/.../admission/HoldIntent.java`: immutable trusted subject/scope/slot/key digest. `HoldPermit.java`: verified signed authority metadata, binding and post-lock time checks.
- `admission-protocol/.../permit/`: strict JWS codec, fixed ML-DSA primitive, pinned keys, per-workspace capacity, bounded metrics and TLS/identity utilities. JSON/cryptography stay outside core.
- `issuer/.../issuer/`: independent Spring composition, pinned caller filter, ledger transactions, signing endpoint and retained-grant recovery. No dependency on the booking app.
- `application/.../admission/`: `HoldCreation` interface and `SignedHoldCreation`, bounded `IssuerClient`, preflight/receipt recovery and verifier wiring.
- `application/.../persistence/`: scoped receipt lookup and `BookingTransaction.redeemHoldPermit(HoldPermit, UUID reservationId, Instant now)`; additive V003 schema and grants.
- `measurement/.../measurement/`: owned PostgreSQL/identity fixture, comparison-only Ed25519 and budget-off wiring, child-process targets, encrypted-byte meter, security scenarios, workload runner and JSON/HTML/Markdown export.
- `compose.yaml`, `Dockerfile.issuer`, `docker/002-issuer-role.sh`, native launchers: isolated role/key provisioning, actual issuer dependency, optional second receiver, explicit PQC rehearsal/measurement commands.
- `docs/ADMISSION.md`, `docs/PQC_MEASUREMENTS.md`, evidence and delivery notes: trust/retry contract, methods, actual observations and limitations.

The production `ReservationService.createHold` gains a required `HoldPermit` argument. Existing domain/database tests receive explicit fixture permits; normal core fresh writes have no unsigned overload. The historical v1 comparison uses a preserved, hashed pre-change JAR, rather than a production bypass.

### Task 1: Permit contract and independently checked cryptography

**Interfaces:** `HoldIntent.of(Actor, UUID workspace, UUID room, Instant start, String key)`; `HoldPermit.requireMatches(HoldIntent)` and `requireLiveAt(Instant)`; `PermitSignatures` supplies a fixed algorithm/length and sign/verify operations; `PermitCodec.sign(HoldPermit, PrivateKey)` and `verify(String, HoldIntent, Map<String, PublicKey>)` return only validated authority. `WorkspaceCapacity.tryEnter(UUID)` returns an AutoCloseable lease or a bounded rejection.

**Files:** core admission values; new protocol module/build/locks; protocol tests and public conformance fixture; root settings and exact verification metadata.

- [x] Write tests for typed binding, exact expiry, numeric bounds, real ML-DSA round trip, altered signature/message, unknown key/profile/algorithm, duplicate fields, oversized/noncanonical envelopes and cross-workspace capacity.
- [x] Run `:admission-protocol:test :core:test`; observe missing behavior before implementation.
- [x] Implement fixed-provider signing, strict decoding and bounded admission. Add an official public ML-DSA verification vector and native-provider interoperability on the pinned supported runtime; document provenance and actual limitations.
- [x] Verify protocol/core tests, Spotless and Javadoc, review every newly resolved dependency hash against canonical bytes, then commit `feat: add strict signed hold permit protocol`.

### Task 2: Durable issuer and mutual service identity

**Interfaces:** `GrantRequest(HoldIntent intent, boolean allowRenewal)`; `GrantLedger.reserve(GrantRequest, String kid): HoldPermit`; `GrantIssuer.issue(GrantRequest): String`. The ledger reserves nonce/claims before signing. `PinnedTls` creates client contexts and resolves an exact peer fingerprint; the issuer accepts only the two configured booking identities for grant issuance.

**Files:** issuer module; V003 admission schema/clock function; role bootstrap; issuer PostgreSQL/HTTPS tests; protocol TLS support and private-material generation CLI.

- [x] Write real PostgreSQL tests for three grants/fourth denial, rolling-boundary equality, concurrent same-key recovery, changed-body conflict, signing failure after debit, one renewal, retention and denied reservation/clock-table privileges.
- [x] Write HTTPS tests for unknown/wrong/missing client identity, wrong service audience/action, bounded bodies and failed ledger/clock/key availability.
- [x] Observe failures, implement ledger locks/indexes, static signing key and mTLS caller pins, then run issuer tests/Javadoc/formatting.
- [x] Commit `feat: add isolated durable permit issuer` after the issuer produces verifiable grants over actual mTLS.

### Task 3: Gated booking and atomic one-use redemption

**Interfaces:** `ReservationService.findHoldReplay(Actor, UUID, UUID, Instant, String): Optional<ReservationView>`; `createHold(..., String key, HoldPermit permit)`; `BookingTransaction.findIdempotency(IdempotencyScope)` and atomic redemption above. `HoldCreation.create(...)` preserves the HTTP signature; production wiring chooses only `SignedHoldCreation`.

**Files:** core reservation service/ports/tests; scoped JDBC adapter; app admission client/config; hold controller; API problems and real PostgreSQL/HTTP integration tests.

- [x] Write failing tests for post-lock expiry, duplicate nonce under different intents, same-key concurrent replay, receipt recovery after outage/expiry, changed fingerprint, membership revocation and zero partial writes on failure.
- [x] Write a slow/oversized issuer response test proving the full two-second deadline and bounded body, plus a quiet-workspace capacity test.
- [x] Implement preflight authority/receipt lookup, issue/verify outside locks and final transactional checks/redemption. Recheck matching receipts when issuance loses a race. Fresh paths fail closed.
- [x] Update existing domain/database fixtures to provide explicit valid authority and update HTTP fixtures to exercise actual issuance. Keep their original booking invariants; do not bypass production controls.
- [x] Run full `verify`, Spotless and Javadoc; commit `feat: redeem PQC hold permits atomically`.

### Task 4: Owned local runtime and safe upgrade

**Files:** issuer image, Compose, native launchers, role/key provisioning, launcher safety tests and runtime documentation.

- [x] Add failing mocked launcher regressions for absent/mismatched issuer material, safe existing-volume role provisioning, issuer startup failure, private-key isolation, chosen loopback ports and foreign ownership refusal.
- [x] Add an owned owner-role provisioning service before migration; never give owner/migration credentials to a receiver or issuer. Generate transport and signing keys into ignored private paths, using no secret-bearing output.
- [x] Start the issuer by default and receiver two only for explicit rehearsal; preserve existing resource/volume ownership checks. Allow a separate local port base for this worktree's smoke runtime.
- [x] Verify both launchers' syntax/regressions and an actual separate-process Compose launch. Prove each receiver cannot read issuer private-key files and the issuer cannot write reservations. Commit `feat: run issuer-backed booking locally`.

### Task 5: Security rehearsal and genuine admitted contention

**Files:** measurement module's security driver, process worker/fixtures and independent state queries; native launcher PQC rehearsal verb; report exporter and tests.

- [x] Write failing scenario/export tests: every required case must have observed assertions; missing prerequisites remain ERROR/INCOMPLETE; synthetic allowlists exclude credentials, cookies, complete tokens and raw runtime dumps.
- [x] Exercise forged bindings/signatures/profiles/keys, expiry during a held SQL lock, same-grant replay across receivers, renewal/signing/receipt races, issuer outage and stopped/drained trust replacement.
- [x] Pre-admit 100 distinct synthetic actors through real issuance and verification, release the business contention barrier across two JVMs, and record actual overlap, admissions and final SQL invariants. Keep early HTTP rejections out of the admitted count.
- [x] Export JSON, Markdown, standalone HTML and SHA-256 inventories; assert redemption/hold/receipt/event consistency independently. Commit `test: add PQC admission security evidence` after actual rehearsal passes.

### Task 6: Frozen comparison, measurements and local delivery

**Interfaces:** comparison target accepts only fixture-owned process arguments and injects Ed25519/budget-off implementations from the measurement artifact. Normal product binaries expose neither switch. Runner emits a versioned `MeasurementReport` with method/workload hashes, per-arm observations, outcomes and uncertainty.

**Files:** `docs/measurement/pqc-v0.2-plan.json`; measurement target/runner/byte-meter/export tests; README, admission/API/threat/architecture/delivery documents and approved spec status.

- [x] Commit the workload definition before evaluating: baseline plus the 2×2, three fixed seeds, identical resource limits, warmup and offered arrivals; latency/CPU/allocation/body/encrypted-byte methods and explicit missing-data handling.
- [x] Pin reproducibility/export tests and absence of comparison dependencies/flags in normal product artifacts before implementation.
- [x] Run physical benign bursts and cross-workspace stress using pre-authenticated synthetic sessions, with login/setup outside timing. Measure eligible intent success by deadline, false positives, p50/p95/p99, stage CPU/allocation and actual TLS bytes through a bounded opaque fixture bridge.
- [x] Run separate logical-decision-time cancellation, hold-expiry/reacquisition and many-valid-actor studies. Explicitly label logical occupancy; do not call compressed logical minutes physical elapsed time or production capacity.
- [x] Gates fixed in advance: zero unauthorized/duplicate effects, benign false positives below 1%, quiet-workspace success at least 95% of its unstressed baseline, at least 50% less unconfirmed occupancy in the declared single-actor expiry study, and ML-DSA benign p95 overhead no more than 150 ms above same-topology Ed25519. Preserve failed gates and residual many-account abuse.
- [x] Run actual repetitions, produce inspectable reports, refresh English docs with observed results and preserve all v0.1 evidence. Run full native checks and browser booking flows against the owned PQC runtime. Commit `docs: record local PQC admission measurements`.

## Completion

Self-review plan/spec interface coverage before Task 1. Keep a task ledger with commands, observed results and consequential rulings. Request one fresh whole-branch review; fix Critical/Important findings with failing regressions and rerun the suite. Integrate the verified work into local main only, preserving runtime credentials and old evidence. Leave clear commands for normal launch, PQC rehearsal and measurements; publish nothing remotely.
