# Slotkeeper

A room-reservation product where ownership, retries and abuse controls can be inspected in code and in actual database observations. Java owns the decisions, PostgreSQL coordinates shared state, and React provides the member and administrator experience.

Fresh holds use a separate issuer, ML-DSA-65 permits and atomic one-use redemption. [Slot alerts](docs/SLOT_ALERTS.md) use Apache Kafka to notify members when a time opens up. The [v0.1.0 release](https://github.com/gbalazsfalvi/slotkeeper/releases/tag/v0.1.0), [original evidence](docs/evidence/v0.1.0/README.md) and existing [English](https://balazsfalvi.hu/work/slotkeeper/) / [Hungarian](https://balazsfalvi.hu/hu/munkak/slotkeeper/) portfolio pages describe earlier milestones.

![Actual signed-path Slotkeeper booking interface](docs/images/slotkeeper-pqc-desktop.png)

## Engineering handbook

[Read the illustrated handbook](docs/handbook/slotkeeper-handbook.pdf) · [Browse the chapters](docs/handbook/README.md) · [Find a route, migration or test](docs/handbook/atlas.md)

Follow one disputed room through admission, a database race, a lost response and independent consumer recovery. The [offline reader](docs/handbook/index.html) includes chapter search and links to the implementation. Download the HTML to use it outside GitHub.

![Slotkeeper system map](docs/handbook/figures/system.svg)

## Follow an event across independent processes

Start the [distributed demo](docs/distributed/README.md) with
`./slotkeeper.ps1 distributed-demo` or `./slotkeeper.sh distributed-demo`.
Sign in as **morgan** at [the local gateway](http://127.0.0.1:4208) and open **Activity > Model comparison**.
Compare four ranked lists, inspect disagreements and trace a member's score to the underlying events.

To follow a booking, open **Activity > Watch Kafka live** before placing a hold.
Keep [the live topic](http://localhost:8087/ui/clusters/slotkeeper/all-topics/slotkeeper.booking-events.v2/messages?limit=100&mode=TAILING)
open in a second tab. The [walkthrough](docs/distributed/README.md#watch-one-booking-in-kafka)
shows how to match a JSON `eventId` to its Elasticsearch result. Follow a reservation
by `correlationId`, compare the search and risk groups, and inspect the
[Schema Registry, retries and dead letters](docs/booking-events/README.md).
Run `./slotkeeper.ps1 events-verify` or `./slotkeeper.sh events-verify` on a separate fixture to exercise recovery.

![Read-only comparison with contributions](docs/distributed/comparison.png)

- [Scaling and recovery study (PDF)](docs/distributed/scaling.pdf) and [interactive report](docs/distributed/scaling.html)
- [Budget-constrained anomaly ranking (PDF)](docs/distributed/ranking.pdf) and [interactive report](docs/distributed/ranking.html)

Across three bursts, the final Elasticsearch audit matched all **1,110,160** PostgreSQL records.
When the last burst first showed zero outstanding receipts, **176,173** events still awaited assessment.
The [recovery run](docs/distributed/resilience.json) also exercised Kafka, Elasticsearch and model outages.

In the synthetic 1% scenario, the hybrid found 5.79 relevant members per twenty reviews on average.
The forest alone found 5.40. The hybrid used 15% rules and 85% forest percentiles. Fuzzy inference
received zero weight in calibration. The [paired results](docs/distributed/ranking.json) include
rare-event conditions where the estimated difference is uncertain. Only deterministic rules open cases.

## Investigate unusual booking behaviour

Start the optional [Booking Intelligence demo](docs/intelligence/README.md) with
`./slotkeeper.ps1 intelligence-demo` or `./slotkeeper.sh intelligence-demo`.
Open [the local app](http://127.0.0.1:4196), sign in as **morgan** and select **Activity > Investigations**.
Compare rule contributions, fuzzy activations and Isolation Forest output on the same history.
Only deterministic alerts open cases. No automated sanctions are applied.

![Workspace investigation with three model assessments](docs/intelligence/review-1440.png)

The [study](docs/intelligence/STUDY.md) compares two synthetic timing regimes, each with 100,000
test episodes. Under irregular timing the forest identified 5,086 positives but produced 1,016
false alerts. The rules identified 2,390 positives with 239 false alerts. See the
[interactive offline report](docs/intelligence/results.html) (download and open locally),
[operational evidence](docs/intelligence/REHEARSAL.md) and [mobile view](docs/intelligence/overview-390.png).

## Watch a booked time

Select **Notify me** on an occupied time. When the current booking is cancelled or the hold expires, **Slot alerts** shows whether that time is still free. **Check time** opens the live calendar. Booking remains an explicit decision.

The cancellation commits before any network call to Kafka. A PostgreSQL outbox retains the event until a consumer has applied it. Two receivers can share the workload, and replaying a message cannot create another alert. The broker carries only two UUIDs. The [walkthrough](docs/SLOT_ALERTS.md) covers the failure cases, the wire format and the real two-browser test.

![Slot alerts showing a newly released room in the desktop app](docs/images/slotkeeper-alerts-desktop.png)

[View the mobile inbox](docs/images/slotkeeper-alerts-mobile.png) · [Inspect recovery and delivery observations](docs/evidence/slot-alerts/README.md)

## What the signed path demonstrates

| Concern | Implemented boundary |
| --- | --- |
| Normal booking product | Scoped workspaces, room availability, temporary holds, confirmation, cancellation, personal bookings and room/activity administration |
| Identity and authority | Server sessions, CSRF, current database membership, workspace-specific roles and object ownership |
| Signed admission | Fixed compact-JWS profile, ML-DSA-65, exact intent binding, pinned service identities and a separate private signing key |
| Durable abuse policy | Three distinct approvals per actor/workspace in ten decision minutes; cancellation and later conflicts do not refund them |
| Replay correctness | Unique issuer/nonce redemption commits with the hold, receipt and event; authorized committed receipts survive issuer outage |
| Bounded work | Strict input sizes, two-second full issuer deadline and nonborrowable workspace crypto positions with no wait queue |
| Inspectable evidence | Actual PostgreSQL/mTLS/HTTP/process tests, 100 pre-admitted actors across two JVMs, frozen comparisons and portable reports |

The normal product always uses ML-DSA-65 and the approval budget. Ed25519 and budget-off comparisons live exclusively in `measurement`; neither product executable depends on it. The browser never receives or submits a permit.

```mermaid
flowchart LR
  B[Browser: session and CSRF] --> R[Booking receivers A and B]
  R -->|Pinned mutual TLS| I[Issuer: private ML-DSA-65 key]
  I -->|Bound, short-lived permit| R
  I -->|Approval ledger role| D[(PostgreSQL)]
  R -->|Atomic redemption, hold and receipt| D
  D -->|Pending releases| P[Outbox publisher]
  P -->|Slot and event IDs| K[Apache Kafka]
  K --> C[Alert consumers]
  C -->|Apply release to matching watches| D
```

## Run locally

Use a Java 21 JDK, Node.js 24.14+ in the 24.x line, Git and a local Docker daemon with Compose. Windows uses PowerShell 7.4+; native Linux uses Bash, Python 3 and `flock`. Dependencies, wrapper bytes and runtime images are pinned. NVM scripts are not needed.

```powershell
./slotkeeper.ps1 up             # Product, private issuer and owned PostgreSQL
./slotkeeper.ps1 pqc-rehearse   # Fresh checks plus JSON / Markdown / HTML security evidence
./slotkeeper.ps1 pqc-measure    # Frozen baseline and 2 x 2 comparison, three fixed seeds
./slotkeeper.ps1 pqc-browser    # Actual desktop/mobile journeys in disposable signed fixtures
./slotkeeper.ps1 status
./slotkeeper.ps1 down           # Retains the owned database volume
```

Linux uses the corresponding `./slotkeeper.sh <action>`. `rehearse` aliases `pqc-rehearse`. `verify` runs the strict native checks without exporting a security report. [Runtime setup, safe upgrades and key isolation](docs/LOCAL_PQC_RUNTIME.md) describe the individual mounts and private configuration.

The normal URL is **http://127.0.0.1:4190**. Synthetic accounts are `alex`, `morgan`, `riley` and `jordan`; the intentionally public local password is `Slotkeeper-Local-Only!`. They are demonstration accounts, not a real-user identity system. Explicit alternate ports are supported on first configuration. Existing owned credentials, reservations and historical receipts survive the additive upgrade.

The canonical local `main` launch was observed against the existing database, including preserved history and a signed hold recovered through the second receiver. [Adoption evidence](docs/evidence/pqc-admission-local-adoption/README.md) records the role/mount checks and qualifies the five line-ending-only differences between measured working bytes and a normal LF Git checkout.

The evidence commands use fresh, loopback-only disposable fixtures and preserve failures under ignored local paths. They do not reset the persistent product database, stop unrelated workloads, publish a repository or deploy a website. The Windows evidence launcher avoids CMD's generated-classpath length limit.

## Check hold expiry and retries without Docker

The browser uses an elapsed-time clock for the countdown. On a lost response,
another click on the same slot must keep the original request identity. A fresh
selection that someone else just booked should disappear instead.

Run these checks from the repository root with Node 24 and npm.

```sh
npm ci --prefix web
npm test --prefix web -- holdExpiry holdRecovery shared/hooks
```

The tests use synthetic HTTP responses. The [expiry walkthrough](docs/WALKTHROUGH.md#optional-expiry-check)
shows the same interaction in the running product. See the [delivery record](docs/DELIVERY.md)
for the scope of the December checks.

## Inspect results

The **scoped mutation** change combines the membership check and fixed-minute rate-limit update into one PostgreSQL statement. The native test measured one connection checkout per authorized mutation admission after the change, down from two. The denied request created no bucket. The first full verification exposed a clock test fixture error. An atomic fixture update fixed it, and all 19 clock cases passed. [First verification attempt](docs/evidence/pqc-scoped-mutation-verification-attempt/README.md).

The November scoped mutation build passed **233 Java tests, 18 React tests, 15 security categories and eight browser cases**. The full original benchmark recorded **54 PASS** across 15 scheduled combinations, of which 15 completed. Of the six gates that previously failed, 6 passed this time. 0 previously passing gates now have a nonpassing outcome. One source-specific run met every frozen gate. That build was adopted locally in November. Two separate receivers completed the signed hold, exact receipt replay and cancellation. The upgrade preserved the existing database history and key material. [November evidence](docs/evidence/pqc-scoped-mutation-performance/README.md) and [local adoption](docs/evidence/pqc-performance-local-adoption/README.md).

The largest measured ML-DSA-65 minus Ed25519 benign p95 difference was **30.59 ms**, against a 150 ms limit. [Actual report capture](docs/images/slotkeeper-pqc-scoped-mutation-comparison.png).

### Previous complete measurement

At the previous execution input, verification passed **232 fresh Java tests, 18 React tests, all 15 security categories and eight actual desktop/mobile journeys**. Java had zero failures/errors/skips across 43 freshly written XML reports; all 70 Gradle tasks executed and browser retries were disabled. These [functional observations](docs/evidence/pqc-timed-driver-correction/README.md) share exact execution input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`.

The previous complete frozen-workload collection was **48 PASS / 6 FAIL**, with execution outcomes **15 PASS** across all fifteen scheduled arm/seed combinations and no source drift. Performance acceptance remained open at that input. Observed benign successes were 2932/3000; quiet-workspace successes under pressure were 1446/1500, across 15/15 and 15/15 observed cohorts respectively. The quiet control completed 1495/1500 eligible requests. The queried invariant-violation count was 0. [Original comparison, every failed gate and start observation](docs/evidence/pqc-timed-driver-complete-performance/README.md).

The physical client uses **BOUNDED_READY_ATTEMPTS_V2**: arrival/retry waits are scheduled within sixteen platform HTTP workers, at most 512 admitted offers and one pending continuation per offer. Actual worker/pending peaks were 16/400. Logical intents include their entire original offered-to-completion interval, including first-dispatch waiting. All offered schedules, retries, deadlines, profiles, acknowledgements, epoch fences and all 54 original gate calculations/thresholds remain unchanged. The [real-HTTP control](docs/evidence/pqc-load-driver-diagnostic/README.md), [specification](docs/superpowers/specs/2026-11-20-bounded-load-scheduling.md) and [scoped review/fix](docs/PQC_TIMED_DRIVER_REVIEW.md) explain this disclosed model change; old/new models are not an unchanged-driver causal pair.

The first collection at this same input retained [49 PASS / 1 valid latency FAIL / 4 INCOMPLETE](docs/evidence/pqc-timed-driver-performance/README.md). One database fixture failed before application traffic. Exactly two fresh owned database checks passed before the [single complete replacement](docs/measurement/2026-11-20-timed-driver-complete-repetition.md). No source or setting changed; the valid previous 293.9637 ms paired-latency FAIL remains. The replacement is also retained literally and does not authorize unchanged repetitions until green. A separate [database-wait/JFR diagnostic](docs/evidence/pqc-timed-driver-wait-diagnostic/README.md) investigates the failing case; selected diagnostic observations never replace acceptance.

The established corrections address independent clock connections, lazy-pool shutdown, cross-slot room serialization, transaction setup round trips and idle retry-worker starvation. Native regressions demonstrate those mechanisms. They do not uniquely explain every historical delay. Shared-host load was observed rather than reserved or established equal across arms; no stable all-pass result, isolated cryptographic cost, production capacity or security certification is claimed. All prior outcomes remain in the [evidence index](docs/evidence/README.md).

[Latest comparison HTML](docs/evidence/pqc-timed-driver-complete-performance/comparison/report.html) · [Fresh security report](docs/evidence/pqc-timed-driver-correction/security/report.html) · [Actual comparison capture](docs/images/slotkeeper-pqc-comparison.png) · [Actual security capture](docs/images/slotkeeper-pqc-security.png)

- [Authority, replay, expiry and trust contract](docs/ADMISSION.md)
- [Measurement method and unchanged thresholds](docs/PQC_MEASUREMENTS.md)
- [Delivery record](docs/DELIVERY.md), [architecture](docs/ARCHITECTURE.md), [HTTP contract](docs/API.md), [threat model](docs/THREAT_MODEL.md)

Evidence commands create fresh, owned, loopback-only disposable fixtures and return nonzero for failed gates or incomplete execution. Raw credentials, keys, permits, sessions, process logs and JFR stay private. Exact historical reproduction additionally requires the excluded baseline JAR with SHA-256 `78b286c6c4526fc0c5f2a576a39feb20fe5dd500052b3c2173dc3f9d959e9542`. A missing or different baseline remains ERROR. No GitHub, release or website publication is included in this correction.

## Engineering and limits

Java 21, Spring Boot 4.1.2, PostgreSQL 18.7, Gradle 9.2.0 and React 19.3.1. `core` has no framework dependency. `application` and `issuer` are independent executables using `admission-protocol`; `measurement`, `verification` and `training-target` remain separate artifacts. Formatting, meaningful Javadoc, strict dependency verification, architecture checks and the core coverage gate run in native verification.

The original two-live-hold cap, four confirmations per local date, nonrefundable confirmation allowance, scoped raw rate limits, room cap and transactional slot assignment remain active. The new approval budget has a usability cost when legitimate users try competing slots. Many valid accounts can still accumulate inventory. The measurements distinguish those cases instead of claiming general bot detection.

Application permits use post-quantum signatures. The internal mTLS channel uses classical TLS 1.3, and the local browser uses HTTP. A compromised trusted receiver, signing key, database writer or host is outside the protection offered by a signature. Decision time is nondecreasing but can pause during a backward wall-clock adjustment. This reference is not a certification, end-to-end post-quantum transport, or a production capacity claim.

Licensed under [Apache-2.0](LICENSE); see [NOTICE](NOTICE), the RFC-vector notice and the packaged [frontend notices](web/public/licenses/third-party.txt).
