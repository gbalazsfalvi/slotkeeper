# Slotkeeper

A room-reservation product where ownership, retries and abuse controls can be inspected in code and in actual database observations. Java owns the decisions, PostgreSQL coordinates shared state, and React provides the member and administrator experience.

**This checkout includes the local signed-admission milestone.** Fresh holds use a separate issuer, ML-DSA-65 permits and atomic one-use redemption. It has not been published in this milestone. The [published v0.1.0 release](https://github.com/gbalazsfalvi/slotkeeper/releases/tag/v0.1.0), [original evidence](docs/evidence/v0.1.0/README.md) and existing [English](https://balazsfalvi.hu/work/slotkeeper/) / [Hungarian](https://balazsfalvi.hu/hu/munkak/slotkeeper/) portfolio pages remain historical records of the earlier product.

![Actual signed-path Slotkeeper booking interface](docs/images/slotkeeper-pqc-desktop.png)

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

## Inspect results

The performance correction passed **54/54 frozen gates** in one complete three-seed, five-arm collection. Fresh verification passed **221 Java results, 18 React tests and all 15 security categories**; all eight desktop/mobile browser journeys passed with retries disabled. All 70 Gradle tasks executed, with no Java failures, errors or skips. The 100-admitted-actor, two-JVM race committed one reservation/redemption/receipt/event, with 99 slot conflicts, zero database timeouts and zero queried invariant violations; its 57 early rejections are separate.

All fifteen arms completed at the same verified input identity, with no drift, selective recovery, workload change or threshold adjustment. Benign successes were **3000/3000**. The normal ML-DSA/budget-on arm's quiet successes were **100, 100, 100 out of 100**. Every paired ML-DSA benign p95 overhead met the 150 ms allowance; the largest observed overhead was 18.38 ms. These are local end-to-end observations, not isolated algorithm costs or a production SLA.

The correction reuses bounded independent clock connections and allows disjoint slots to share room-read protection while preserving exclusive slot and room-update protection. [Cause investigation and limits](docs/research/2026-11-19-pqc-performance-correction.md) distinguish these mechanisms from client queueing and shared-host timing. The original **49 PASS / 5 FAIL** collection and the first correction's **52 PASS / 2 FAIL** collection remain inspectable; neither was overwritten.

The nonrefundable approval policy still reduces single-actor logical occupancy by 77.78–77.78%. That reduction comes from policy, while signatures establish authority. Many valid actors and charges for occupied-slot approvals remain deliberate residual abuse/usability limits; the complete logical studies are reported alongside physical timing.

[Final evidence and download](docs/evidence/pqc-admission-performance/README.md) · [All repetitions and ranges](docs/evidence/pqc-admission-performance/comparison/analysis.md) · [Comparison capture](docs/images/slotkeeper-pqc-comparison.png) · [Security capture](docs/images/slotkeeper-pqc-security.png) · [Mobile booking](docs/images/slotkeeper-pqc-mobile.png)

- [Signed authority, expiry, renewal and trust contract](docs/ADMISSION.md)
- [Measurement method, frozen gates and interpretation](docs/PQC_MEASUREMENTS.md)
- [Frozen workload committed before evaluation](docs/measurement/pqc-v0.2-plan.json)
- [Observed delivery and validation](docs/DELIVERY.md)
- [Architecture](docs/ARCHITECTURE.md), [HTTP contract](docs/API.md), [threat model](docs/THREAT_MODEL.md)

Security runs write fresh directories under `artifacts/pqc-security/`. Measurements use `artifacts/pqc-measurements/`. Each includes typed observations, standalone HTML, Markdown, source/workload identities and exact-byte SHA-256 inventories. FAIL, ERROR and INCOMPLETE remain visible. An interrupted directory without a completed report is incomplete.

Evidence commands return a nonzero exit code for a failed gate as well as for incomplete execution. The completed report identifies which occurred. The original corrected attempt retained a prerequisite ERROR; its separately recorded recovery completed that missing arm, and the assembled comparison still fails five acceptance gates.

The exact five-arm comparison also needs the preserved pre-change binary at `.local/v1-baseline/application-v1-baseline.jar`, SHA-256 `78b286c6c4526fc0c5f2a576a39feb20fe5dd500052b3c2173dc3f9d959e9542`. It is present in the author's local environment and excluded from Git. A missing or different baseline remains ERROR; the harness cannot silently substitute an unsigned mode in the new product. The method document explains this reproducibility boundary.

## Engineering and limits

Java 21, Spring Boot 4.1.2, PostgreSQL 18.7, Gradle 9.2.0 and React 19.3.1. `core` has no framework dependency. `application` and `issuer` are independent executables using `admission-protocol`; `measurement`, `verification` and `training-target` remain separate artifacts. Formatting, meaningful Javadoc, strict dependency verification, architecture checks and the core coverage gate run in native verification.

The original two-live-hold cap, four confirmations per local date, nonrefundable confirmation allowance, scoped raw rate limits, room cap and transactional slot assignment remain active. The new approval budget has a usability cost when legitimate users try competing slots. Many valid accounts can still accumulate inventory. The measurements distinguish those cases instead of claiming general bot detection.

Application permits use post-quantum signatures. The internal mTLS channel uses classical TLS 1.3, and the local browser uses HTTP. A compromised trusted receiver, signing key, database writer or host is outside the protection offered by a signature. Decision time is nondecreasing but can pause during a backward wall-clock adjustment. This reference is not a certification, end-to-end post-quantum transport, or a production capacity claim.

Licensed under [Apache-2.0](LICENSE); see [NOTICE](NOTICE), the RFC-vector notice and the packaged [frontend notices](web/public/licenses/third-party.txt).
