# Architecture

Slotkeeper is a local, synthetic room-reservation reference with a modular booking application and a separate admission issuer. PostgreSQL owns shared state and concurrency. The browser displays decisions; the application authenticates and authorizes them. The independent verification runner records observations rather than supplying product authority.

**Verification status:** the local v0.1.0 gate passed. [DELIVERY.md](DELIVERY.md) and the [original evidence](evidence/v0.1.0/README.md) record the exact tested revision and observations.

## System map

[Engineering handbook](handbook/README.md) · [Module, route and schema inventory](handbook/atlas.md) · [Decision records](decisions/README.md)

![Distributed booking and analytics paths](handbook/figures/system.svg)

The diagram below focuses on the booking and alert paths. The distributed profile adds a schema-aware publisher and two consumer groups, followed by search and assessment work. See the [event contract and fault drills](booking-events/README.md) for the exact delivery boundary.

## Components and dependencies

```mermaid
flowchart LR
    Browser[React browser] -->|session and CSRF| App[Booking receivers]
    App --> Core[Framework-free core]
    App -->|pinned mutual TLS| Issuer[Independent issuer]
    Issuer -->|own ledger and clock capability| DB[(PostgreSQL)]
    App -->|booking transactions| DB
    DB -->|leased release pointers| Relay[Receiver publisher]
    Relay --> Kafka[Private Kafka topic]
    Kafka --> Inbox[Receiver consumer group]
    Inbox -->|apply alert and retire pointer| DB
    Measure[Isolated measurement artifact] -->|owned fixtures only| App
```

The normal project edges are `application -> core + admission-protocol + analytics`, `issuer -> admission-protocol`, and `admission-protocol -> core`. The issuer has no application dependency. `measurement` may compose both only in its own separate classpath; neither normal product artifact contains it, `verification` or `training-target`.

| Module | Responsibility |
| --- | --- |
| `core` | Immutable policy/authority values, transitions, use cases and persistence ports; no framework, HTTP, JDBC or JSON |
| `admission-protocol` | Closed JWS profile, fixed ML-DSA-65 primitive, pinned TLS, offline key bootstrap, workspace capacity and numeric telemetry SPI |
| `issuer` | Independent mTLS-only executable, durable nonrefundable grants, one renewal and issuer-only signing material |
| `application` | Authenticated browser API, receipt-first orchestration, public-key verification, atomic booking/redemption, JDBC adapters and packaged React UI |
| `analytics` | Framework-independent event windows, rule contributions and fuzzy scoring shared by research and workers |
| `measurement` | Owned disposable fixtures, Ed25519/budget-off comparison DI, physical/logical studies and typed portable reports |
| `verification` / `training-target` | Preserved v1 verifier and separate intentionally vulnerable teaching artifact; excluded from normal runtime |

## Separate processes and privileges

Normal local operation starts one booking receiver on `127.0.0.1:4190`, a private issuer and an owned database on loopback port `55419`. Compose's explicit rehearsal profile can add a second receiver on `4192`; the teaching fixture remains separate on `4193`. Alternate owned loopback ports are supported. [Runtime details](LOCAL_PQC_RUNTIME.md) describe ownership checks, existing-volume provisioning and exact mounts.

A receiver receives its own TLS identity/trust and the signing public key. Only the issuer mounts the private signing key. The issuer database role can write its ledger and execute an argument-free fixed-search-path clock capability; it cannot read/write reservations or directly update the clock. The booking role retains booking authority. Neither receives schema-owner credentials. Existing volumes use owner-only role provisioning before additive V003/V004 migrations.

The `measurement` artifact is intentionally a separate composition. It registers comparison beans before the normal conditional defaults; no request header, browser field or product configuration flag selects a classical algorithm or disabled budget. Its native JVM file paths are an owned-host fixture, while actual Docker mounts establish the product's key-file separation.

## Slot alerts

The [alert pipeline](SLOT_ALERTS.md) runs inside each booking receiver. Every receiver has a publisher and a consumer on dedicated threads. The slot lock orders subscription against release. V005 adds a release trigger to the existing append-only event table. It inserts an outbox entry in the same transaction only when a watch exists. The issuer, session and signed-hold contracts are unchanged.

The Kafka topic partitions by slot. A consumer resolves membership and assignment from PostgreSQL, updates the matching private subscriptions and retires the outbox entry in one statement. The inbox always checks current availability. An independent time-based cleanup retires rows after their slot starts. The normal Compose launch includes a local broker with a persistent project volume. Isolated measurement fixtures without a bootstrap endpoint expose an empty disabled inbox and start no Kafka workers.

## Signed creation flow

1. Authenticate the browser/session/CSRF and derive actor/scope on the server. Current membership and strict typed input precede external issuance.
2. An exact committed receipt returns the current authorized reservation without contacting the issuer. This also supports authorized historical v1 receipts.
3. A fresh intent binds actor, workspace, operation, room, normalized slot and SHA-384 of the validated retry key. The mTLS issuer atomically reserves a charge and nonce before signing.
4. Verify the closed profile, fixed key/algorithm, signature and typed binding outside booking locks. The internal envelope is capped at 8 KiB; the complete issuer call has a physical two-second deadline.
5. The framework-free core requires a verified `HoldPermit` for a fresh hold. After actor/room/slot/reservation locks it observes fresh durable time, rechecks current membership and requires `decisionTime < exp`.
6. Unique `(issuer, nonce)` redemption, reservation, assignment, receipt and event commit in one transaction. Any failure rolls all booking effects back, while the earlier issuance charge remains.

The lease covers at most two admission jobs per process, one reserved per configured workspace, with no waiting queue. The signature's lifetime is at most 30 decision seconds. Three distinct approvals are allowed per actor/workspace in ten decision minutes. One expired-intent renewal retains its nonce, immutable intent/key and original charge window. Details and outage/race semantics are in [ADMISSION.md](ADMISSION.md).

## Identity and request boundary

Spring Security authenticates local accounts with Argon2id and an opaque `SLOTKEEPER_SESSION` cookie. Spring Session JDBC lets both app processes use the same session state. Login changes the session ID; logout invalidates the shared server session. The local cookie is HttpOnly, SameSite=Lax, Path=/, with a 30-minute idle timeout and `Secure=false` for local HTTP.

An authenticated principal supplies only the actor identity. The adapter checks account availability, and scoped operations read current workspace membership from PostgreSQL. A path parameter selects the requested workspace; it does not confer authority. Object queries include workspace and owner predicates. Admin room/activity access checks the role in that workspace. PostgreSQL composite foreign keys reinforce relationship scope; the database does not implement per-workspace row-level security.

CSRF protection covers login, logout and state-changing requests. Clients obtain `/api/csrf` and refresh the token after login. Typed DTOs reject unknown properties, duplicate JSON keys and trailing documents. Request bytes and login fields are bounded before parsing/password work. Exact paths, views, errors and limits are in [API.md](API.md).

## Reservation transaction

The core use case executes through `BookingUnitOfWork`. The JDBC adapter supplies one transaction for the business effect, slot assignment, retry receipt and event. After signed hold preflight, the transactional mutation path uses this order:

1. Resolve the authenticated actor and current scoped authority; validate typed input. Shared traffic admission completes before booking locks.
2. For hold/confirmation, insert or lock the scoped idempotency row and validate its fingerprint. An authorized replay returns the existing identity's current state.
3. Lock the actor/workspace guard, then the target room/slot rows, then the relevant reservation rows.
4. Obtain durable nondecreasing booking time from `DatabaseTime` after those locks. Check schedule, expiry, ownership, room state and allowances against this time.
5. Reconcile an expired old assignment if necessary; persist the new state, assignment, receipt, successful event and one-use redemption atomically.

The actor guard serializes allowance decisions across rooms for the same actor/workspace. Slot locks serialize competing actors. A unique workspace/room/start identifies a slot; its single assignment references a reservation in that same workspace and slot. Releasing a slot checks the expected reservation ID, so an old cancellation cannot clear a replacement assignment.

The adapter sets a five-second lock timeout, ten-second statement timeout and fifteen-second transaction timeout. Contention/dependency failures return bounded safe errors; they do not commit a partial booking. These budgets are local reference settings, not throughput guarantees.

## Time and state

```mermaid
stateDiagram-v2
    [*] --> HELD
    HELD --> CONFIRMED: confirm before deadline
    HELD --> CANCELLED: owner releases live hold
    HELD --> EXPIRED: deadline reached
    CONFIRMED --> CANCELLED: owner cancels
    CANCELLED --> [*]
    EXPIRED --> [*]
```

Slots are half-open UTC intervals `[startAt, endAt)` of 30 minutes. Selectable dates are today through today+6 in the workspace's named zone, with starts from 09:00 through 16:30. Past starts are unavailable. A hold expires at the earlier of creation+120 seconds and slot start; confirmation at the exact deadline is rejected.

Reads project an elapsed HELD reservation as EXPIRED even before cleanup persists the transition. The bounded expiry worker locks the room before its slot and reservation, obtains fresh booking time and releases only the expected assignment. It skips busy rooms/slots and does not acquire actor guards after slot locks. Correctness does not depend on a browser countdown or the cleanup schedule.

`DatabaseTime` atomically advances a singleton PostgreSQL row to `greatest(last_observed, clock_timestamp())` through a bounded independent autocommit connection. Observations survive a business rollback and do not hold the shared clock lock while waiting on booking locks. This prevents a backward wall-clock observation alone from reviving an elapsed hold or placing an action before reservation creation. Booking time can pause while a regressed wall clock catches up; the 120-second limit is measured on this logical timeline, not guaranteed physical elapsed time. Framework session expiry and rate windows remain separate wall-clock mechanisms. See [ADR 0005](decisions/0005-durable-booking-time.md) for the observed fault, guarantees and limits.

Each actor/workspace has at most two unexpired holds. Four successful confirmations are allowed per slot-local date. `confirmedAt` remains recorded after cancellation, so cancellations do not refund that allowance. Disabling a room blocks new holds while preserving existing reservations. Room creation is capped at 20 per workspace, including disabled rooms; a workspace room guard serializes the cap check and initial seven-day slot creation in one transaction.

## Durable retries and admission

Idempotency is scoped by workspace, actor, operation and key. The fingerprint uses validated typed fields in an explicit order, normalized UUIDs/instants and the operation name. Same-key/same-input retry returns the same resource identity and its current authorized state; changed input returns `409 IDEMPOTENCY_CONFLICT`. The receipt and first effect commit together. Retention is 30 days and at least through slot end; an expired booking horizon also prevents recreation of a past slot after cleanup.

Atomic PostgreSQL buckets enforce UTC fixed-minute limits: login 20 per actual peer, anonymous CSRF creation 60 per actual peer, and authenticated workspace mutations 60 per actor/workspace. Current membership is checked before allocating an actor/workspace bucket, so arbitrary scope IDs cannot grow that bucket inventory. `Retry-After` reaches the next window. Forwarding headers do not change the peer. A boundary-spanning burst can consume two windows; these are not rolling-window or internet bot-detection claims. Password verification additionally has a four-worker budget per app process.

## Verification and evidence boundary

Domain tests explain state/policy decisions; they cannot prove SQL locking. PostgreSQL integration tests exercise constraints, transactions and expiry. The independent 100-attempt exercise uses two JVMs on the production booking path below HTTP rate admission. Integration tasks always execute; database/process observations are not restored from a task cache. HTTP burst results are retained separately. A12 releases 100 HTTP attempts together; A11 exercises application rate policy with 130 requests and an explicit eight-operation in-flight budget so its transport demand stays bounded. Session tests use two app processes; browser tests cover member/admin/conflict/workspace/mobile journeys.

The historical v0.1 rehearsal inventories A01–A12, teaching positive control T01, shared-session check S01 and read-only database/privilege check S02. Reports retain `PASS`, `FAIL`, `ERROR` and `INCOMPLETE`, request/status/code observations and independent state assertions. Missing evidence cannot become success. The exporter writes sanitized JSON, Markdown, escaped standalone HTML and SHA-256 inventories into a fresh directory. The instance marker helps prevent accidental targeting; it is not authentication or a security attestation.

See [THREAT_MODEL.md](THREAT_MODEL.md) for trust assumptions and [decision notes](decisions/README.md) for the tradeoffs behind this structure.

The product and teaching fixture use separate owned Docker bridge networks. Host publications are explicitly IPv4 loopback. These bridges are not an outbound-traffic sandbox; no egress-isolation claim is made. The observed Docker Desktop host (Engine 29.8.1) did not forward published ports on an internal-only bridge in the first run, so the final local setup uses ordinary separate bridges. The teaching image receives no product network membership, database credentials or shared volume.

## PQC evidence boundary

The new security rehearsal uses explicit same-run test identities and independent PostgreSQL counters. Its two-process 100-actor race counts only intents actually issued and verified before the SQL barrier. Early admission rejections and rolled-back SQL lock timeouts remain separate observations. Trust replacement proves that changing a file does not revoke an in-memory key; stopped/drained receivers load the new static trust set.

[The frozen comparison method](PQC_MEASUREMENTS.md) distinguishes physical deadlines from logical clock advances, calling-thread instrumentation from whole-process CPU, and compact-envelope lengths from encrypted TLS stream bytes. Historical evidence remains preserved; a current test pass does not rewrite a published v0.1 observation.

The current `pqc-rehearse` command has a different fixed catalog: verification execution, strict permit profile, official vector, issuance policy, service identities, post-lock expiry, atomic redemption, outage receipt recovery, nonrefundable approvals, renewal/signing races, 100 admitted intents, cross-replica replay, stopped/drained trust replacement, retention and legacy receipt compatibility. It runs fresh native checks in disposable fixtures and exports current evidence. It does not relabel the historical A01–S02 report or require a reset of the persistent product database.
