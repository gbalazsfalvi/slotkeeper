# Local delivery record

## Engineering handbook / 16 December 2026

The [local handbook](handbook/README.md) documents the product at e95f56f. It includes 32 chapters, two appendices, 20 vector diagrams and a [generated implementation atlas](handbook/atlas.md). Four [decision records](decisions/README.md) describe the admission, alert, analytics and review boundaries. The [build procedure](../scripts/handbook/README.md) keeps the print and browser editions tied to the same Markdown. This documentation change adds no application code and leaves frozen evidence intact.

## Versioned booking events / 16 December 2026

- Local distributed demo and disposable `events-verify` fixture only. [Contract, routing, recovery, measurements and screenshots](booking-events/README.md). Historical v1 studies and release assets are unchanged.
- Both [individual](booking-events/individual.json) and [batched](booking-events/batched.json) trials passed on a fresh PostgreSQL, Kafka, Schema Registry and Elasticsearch stack. Each reconciled 1,662 documents. The compatibility probe rejected a changed room type. The risk handoff recovered on attempt three, exhausted after four on a second event, then accepted a targeted redrive without moving the search receipt. Both groups parked invalid input without copying its payload.
- The live viewer exposed JSON schema version 1 for the v2 subject and two stable groups with two members each. A browser created and released a signed hold. Both IDs matched across the ledger, stream and Event explorer. The 1440 px and 390 px Playwright journeys passed after the preview order change.
- A cold-login test initially released the four active jobs before all competing requests had reached the budget. Its barrier now requires all four competing jobs to report overload. The application check passed with the stronger assertion. The first full verification overlapped with demo startup and observed HTTP 200 on an idempotent hold replay in FixtureSmokeTest where it requires HTTP 201. The exact timing cause was not isolated.
- The final strict `verify` with a single Gradle worker ran after the demo startup and browser checks. It passed in 9 minutes 47 seconds with the original 201 assertion and deadlines intact. Gradle XML results across the modules contained 262 JVM tests including 80 integration tests, zero failures and zero skipped. All 40 web tests passed. Both live v2 groups reported zero lag.
- The launcher tests, shell syntax, web formatting, type checking, 12 Python tests and 15 frozen study hashes passed.

## Kafka live viewer / 16 December 2026

- Added [a local walkthrough](distributed/README.md#watch-one-booking-in-kafka) and a demo-only Kafbat UI. Startup checks the active cluster name, read-only status and all three partitions of the analytics topic. The observer publishes only on IPv4 loopback. Its read-only access spans the demo cluster.
- The initial readiness test failed on the missing adapter and the first browser test failed on the missing link. Both passed after implementation. The PowerShell demo rebuild and launch succeeded. All 40 web tests, TypeScript, Prettier, ten offline Python tests and the two gateway browser journeys passed. The desktop journey opened the Live view and verified that message production was disabled.
- A separate end-to-end check opened a live subscription, created a fresh signed hold through the booking UI and released it. Both event IDs matched the PostgreSQL booking ledger, Kafka message values and Elasticsearch results in Event explorer. Only synthetic history remains. This change is local.

## Distributed Booking Intelligence / 16 December 2026

[Reproduction guide and receipts](distributed/README.md) | [Scaling and recovery](distributed/scaling.pdf) | [Ranking study](distributed/ranking.pdf)

- Split transactional capture, broker publication, consumption, scoring and search across local processes. The distributed demo uses two API instances, a gateway and independent worker processes. Prometheus returned five healthy targets. Grafana returned eight panels. Kibana reported available.
- Strict Gradle verification completed in 12 min 51 s (19 tasks executed, 59 up to date). Current XML includes 180 Java unit tests and 80 integration tests with zero failures, errors or skips. Forty web tests, TypeScript, Prettier, sixteen mocked launcher cases and eight offline study/workload checks passed. The Bash entry point received a syntax check. Native Linux deployment was not tested.
- Fresh verification compared 560 stored documents and checked four budgets, ranks, overlap, access boundaries and a read-only review path. Chromium passed at both 1440 and 390 CSS pixels through the gateway as well as against the direct receiver. A demo redeploy exposed stale upstream addresses. Gateway recreation and both receiver identities were checked on the repaired launch.
- Recovery exercised dependency outages, replay, worker loss, late arrivals, a review version race, a malformed pointer, one failed bulk item among 1,000 and alias cutover under concurrent writes. The final field audit matched 14,569 documents and the two review records survived.
- The primary signed run retained all 180 holds, including warm-up. It recorded 120 timings across twenty trials. In the ten two-receiver trials the fourth measured hold exceeded one second ten times. A separate control warmed each receiver directly and measured sixty holds. None exceeded one second. The fourth-position median changed from 1,323 to 122 ms. This is a post-hoc diagnostic with variable host contention. Four earlier command errors remain in [the attempt log](distributed/attempts.json).
- A real 3,600.55-second paced run drained 18,000 new events on the initial split build. The final database count including the seed was 18,160. Field-level search reconciliation belongs to the separate burst and recovery experiments.
- The 10,000, 100,000 and 1,000,000 event bursts drained in 17.617, 92.717 and 3,528.776 seconds after insertion and statistics collection. All 1,110,160 documents matched the source, including 160 initial events. At the first zero-receipt-backlog observation, 83,928 events still awaited indexing and 176,173 awaited assessment. The largest burst averaged 261.5 events per second including setup, excluding the reconciliation pass.
- Six ranking tests passed. The isolated model image reproduced the frozen calibration and all 320 paired seed/rate/budget hit-count comparisons. In 1,040,000 synthetic member-days, the selected weights were 15% rules, 0% fuzzy and 85% forest percentiles. At 1% prevalence with twenty reviews, the hybrid improved precision by 1.98 percentage points over raw forest ranking (paired seed interval 1.58 to 2.38). This experiment has no production labels.
- Earlier publication covered the nine commits through `1740d03` and [the successful GitHub run](https://github.com/gbalazsfalvi/slotkeeper/actions/runs/49752373335). This distributed extension, its evidence and workflow changes remain local.

## Booking Intelligence / 16 December 2026

[Launch and architecture](intelligence/README.md) | [Study](intelligence/STUDY.md) | [Operational evidence](intelligence/REHEARSAL.md) | [Offline comparison](intelligence/results.html)

- Added the optional analytics stream, scoped event search, three side-by-side assessments and an audited human review process. The demo remains isolated from normal reservations.
- The initial red tests failed on absent model and decision types. The first Java documentation run rejected missing descriptions. A subsequent verification attempt detected formatting drift while two Java classes were being changed. Both were formatted and the original checks were rerun with no gate changes.
- Gradle verify completed successfully with strict dependency verification, 78 tasks (22 executed, 56 up to date), including 74 application and six measurement integration tests. A follow-up analytics check covered three additional tests. Current XML totals are 255 Java tests, no failures, errors or skips, including existing up-to-date tests.
- Forty web tests, two Chromium intelligence journeys at 1440 and 390 CSS pixels, two Python protocol tests, sixteen mocked launcher regression cases and the web formatting check passed. The two interactive report modes and narrow layout were checked in Chromium.
- The shared verification driver passed a fresh isolated rehearsal with three dependency outages, replay, a version race, tenant checks and reconstruction of 167 documents. PowerShell demo, paired measurement and benchmark launchers ran on Windows. The native Linux launcher was not exercised end to end.
- Both ten-cohort experiments and the exact predictive reproduction are retained. The model exceeded its 1% calibration ceiling on the held-out population. The existing long PQC performance campaign was not repeated. The results are synthetic and local only. No release, external push or portfolio deployment was performed.

## Slot alerts · 15 December 2026

The [implementation and reviewer walkthrough](SLOT_ALERTS.md) describe the
assignment-scoped inbox, PostgreSQL outbox and Kafka delivery group. The first
HTTP contract check returned 404 before the endpoint existed. The first
two-receiver integration test timed out waiting for an event before the Kafka
workers were connected. Adding the publisher and consumer made the same
observation pass. A separate Kafka group checked the UUID bytes and empty
headers. A malformed record followed by a duplicate did not cause an extra
delivery. The disabled dismissal case initially returned 404 and now returns
503 consistently with disabled registration.

The early Compose run used a separate private project and a real single-node
broker. During one confirmed cancellation the broker was stopped. The database
showed one queued event and two undelivered subscriptions while the booking
was already cancelled. After restarting the broker, the two clients observed
the opening in **31,030 ms** and **30,828 ms** from the cancellation response.
The next database snapshot found zero pending events and zero undelivered
subscriptions. This is an observed recovery example, not a latency threshold.

The client suite initially failed to find the watch action. A later idle-tab
regression showed that polling would keep touching an inactive session. Both
cases are covered in the passing 40-test web suite. The first desktop and mobile
Playwright run passed on an independent Compose fixture. Visual review found
the mobile admin navigation required horizontal scrolling. The follow-up
added a second navigation row. Both browser journeys passed again, including
the admin navigation visibility check. See the [desktop](images/slotkeeper-alerts-desktop.png)
and [mobile](images/slotkeeper-alerts-mobile.png) inboxes from that run.

A separate integration test temporarily made PostgreSQL reject the inbox write.
The cancellation succeeded. Kafka showed no committed progress until the write
could succeed. The same record then produced one visible alert and one offset
commit. The clean, uncached verification at `b0fa740` passed 248 Java tests,
40 web tests and the independent 100-request contention check. The signed
browser regression suite passed all eight cases. The report checker passed
six tests, including malformed, incomplete and duplicate observations.

The [local observation record](evidence/slot-alerts/README.md) separates
the early broker recovery run from the completed product and the full
restart drill. These checks do not replace the signed-path performance
comparison or change its acceptance criteria.

The extra archive check at `003ef89` failed during cleanup of a Windows-locked
issuer log. The [clean archive recheck](evidence/slot-alerts/README.md#clean-archive-recheck)
at `446751b` passed 74 application integration and 15 application unit cases
after a bounded fixture cleanup change. No booking or measurement threshold changed.

## Packaging and regression checks · 15 December 2026

After splitting the browser suites, a clean npm install passed all 21 focused
checks from the [README](../README.md#check-hold-expiry-and-retries-without-docker)
and all 34 web tests. The full web suite also passed with the host time zone
set to America/Los_Angeles and Asia/Tokyo. All seven files in the clean Vite
build matched the Spring Boot JAR's static resources byte for byte.

The Docker-independent checks ran 155 Java tests across six modules with
no failures or skips. Docker was offline, so Testcontainers could not initialise
`IssuerHttpsTest`. The PostgreSQL integration suite and full verification
remain unverified for this build.

## Availability refresh and receipt recovery · 15 December 2026

The booking UI now distinguishes an unsent selection from an attempt whose
response was lost. See [the retry policy](ADMISSION.md#nonrefundable-policy-and-recovery).
The frontend build, Prettier and all 34 web tests passed. A production-bundle
Chromium check used synthetic HTTP at 1440 × 1024 and 390 × 844. Both widths
passed all three cases. A stale selection submitted no request. A connection
reset and an HTTP 503 each recovered on manual retry with identical request
bytes and the same idempotency key. These checks cover browser behavior only.

## Hold expiry in the browser · 15 December 2026

Returning to booking details after a release prompt now preserves the displayed
time remaining. The booking card and its dialogs share a monotonic deadline
from the last response. An expired prompt closes without issuing a cancellation.
Late clicks are checked again before submission. A server `HOLD_EXPIRED` result
updates the card, open details and matching booking summary immediately.
PostgreSQL remains authoritative for transitions.

The production frontend build, Prettier and all 28 web tests passed. A separate
local Chromium check used synthetic HTTP responses and real 120-second timers
at 1440 × 1024 and 390 × 844. All six journeys passed across the summary,
booking card and details. Returning from the release prompt after 90 seconds
showed 30 seconds remaining on both screens. Neither expiry nor dialog dismissal
submitted a cancellation. See the [manual check](WALKTHROUGH.md#optional-expiry-check).
This exercise did not repeat the signed admission benchmarks below.

## Scoped mutation admission

The **scoped mutation** change combines the membership check and fixed-minute rate-limit update into one PostgreSQL statement. The native test measured one connection checkout per authorized mutation admission after the change, down from two. The denied request created no bucket. The first full verification exposed a clock test fixture error. An atomic fixture update fixed it, and all 19 clock cases passed. [First verification attempt](evidence/pqc-scoped-mutation-verification-attempt/README.md).

The November scoped mutation build passed **233 Java tests, 18 React tests, 15 security categories and eight browser cases**. The full original benchmark recorded **54 PASS** across 15 scheduled combinations, of which 15 completed. Of the six gates that previously failed, 6 passed this time. 0 previously passing gates now have a nonpassing outcome. One source-specific run met every frozen gate. That build was adopted locally in November. [November evidence](evidence/pqc-scoped-mutation-performance/README.md).

The normal Docker launch and signed cross-receiver flow passed. The first receiver created one hold with HTTP 201, and the second returned its exact committed receipt with HTTP 200. Cancellation completed. SQL observed one grant, one redemption, one hold, one receipt and two events for that exercise. The adoption preserved 23 preexisting reservation IDs, 30 receipts, 50 events, 17 configuration values and 12 key and transport material files. The resulting local checkout matched the measured Java sources, with five verified line-ending differences in non-Java files. [Local adoption and source evidence](evidence/pqc-performance-local-adoption/README.md).

## Previous complete measurement — timed client

Final measured input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290` passed **232 Java tests/43 new XML reports, 18 React tests, 15/15 security categories and 8/8 actual browser cases**, retries disabled. All seventy Gradle tasks executed. [Functional evidence](evidence/pqc-timed-driver-correction/README.md).

The complete replacement recorded **48 PASS / 6 FAIL**, execution outcomes **15 PASS**, all fifteen combinations retained and source drift false. [Original comparison and exact failures](evidence/pqc-timed-driver-complete-performance/README.md). Actual observed success totals: benign 2932/3000, quiet-stressed 1446/1500; queried invariant violations 0. Physical worker/pending peaks 16/400 remain within 16/512. These observations do not satisfy current performance acceptance.

The first same-input result remains [49 PASS / 1 FAIL / 4 INCOMPLETE](evidence/pqc-timed-driver-performance/README.md). Its PostgreSQL-bootstrap ERROR preceded application traffic. Two fresh owned database checks passed before the [one complete replacement declaration](measurement/2026-11-20-timed-driver-complete-repetition.md); no code, threshold, resource, workload, TCP option or timing value changed. The valid earlier latency FAIL remains. A [separate targeted diagnostic](evidence/pqc-timed-driver-wait-diagnostic/README.md) observes database state and owned-process JFR; it cannot replace any acceptance gate. No further unchanged performance repetition was run.

The client model changed earlier to BOUNDED_READY_ATTEMPTS_V2, with the same sixteen platform workers/512 admitted offers and every original offered deadline/retry/fence. The [real-HTTP control](evidence/pqc-load-driver-diagnostic/README.md) and [scoped review](PQC_TIMED_DRIVER_REVIEW.md) demonstrate that scheduling mechanism and the Important logical-peak fix. The original product clock/lifecycle/locking and transaction-round-trip corrections retain native regressions. None establishes the unique cause of every shared-host delay.

At this earlier input, the performance result prevented local adoption. All earlier raw exports and source identities remain immutable in the [evidence index](evidence/README.md). The previous residual report/UI captures are preserved under their `-residual.png` names; current captures show the actual latest FAIL and fresh same-input security/browser observations. The owner prohibited foreign-container intervention; none occurred. No GitHub, release, website or machine-policy action occurred.

## Performance correction — local investigation

The owner requested a correction of the five recorded performance failures without relaxing the frozen gates. The first concrete cost was the product decision clock's per-observation physical PostgreSQL connection and authentication. A new actual-PostgreSQL trigger regression reproduced **40 distinct backends for 40 observations**. The bounded independent pool now reuses **one backend for those same 40 observations**, while preserving independent commits and the existing two-position limit.

The clock/native lifecycle class passed all 17 results, including nine new reuse/ownership/closure cases. The occupied-primary-pool, rollback, monotonicity, permission and blocked-clock regressions remained green; Javadoc passed. These targeted checks do not yet establish that all five load gates are corrected. Selected diagnostic comparisons and a complete unchanged three-seed/five-arm repetition follow. Original failed evidence remains unchanged.

The selected preserved-binary diagnostic reproduced 830.37 ms benign p95 and 83/100 quiet successes before reuse; the corrected distribution observed 90.60 ms and 100/100. Only the application JAR differed among 100 loaded artifacts. [Typed diagnostic exports](evidence/pqc-clock-reuse-diagnostic/README.md) and [cause investigation](research/2026-11-19-pqc-performance-correction.md) preserve the substantial residual quiet latency and limits of causal attribution.

The first full correction verification retained a formatting ERROR; the next retained a setup ERROR in `HttpSecurityTest.scopedRoleNeverBecomesAGlobalAdmin`, with a client `BindException` and contemporaneous Windows TCP endpoint-reuse event. A new held-owner/nested-query regression reproduced 41 physical backends and passed with two after the native fixtures adopted a test-only bounded owner pool. All 15 HTTP cases then passed, with unchanged authorization assertions. Full verification is repeated under the new exact source identity; neither earlier attempt is a successful release gate.

An intermediate full verification passed all 70 tasks and 15 security categories at source `4287c576caaca0f376e05c4b1100798fa8a637c22ebf4d06c3ae1134dd7cb729`. The subsequent lifecycle audit pinned one short-lived measurement clock caller: a new regression observed 40 residual backends before closure and zero afterward. Both fixture-connection cases then passed. Final verification includes that additional regression and its separately recorded source identity.

The next fresh whole verification passed **218 Java results**, **18 React tests**, fifteen security categories and all eight actual browser journeys at input `aab58481234c4c2f4917490b278477574fe8def708df368bcf6ada2fe5e15fe8`. Its complete fifteen-arm comparison retained **52 PASS / 2 FAIL**, with unchanged workload and no source drift. Seed-one Ed25519/budget-on missed three benign deadlines; ML-DSA/budget-off exceeded its paired p95 allowance. Those are real failures, even though the originally failing five gate combinations passed in that repetition.

The next native regression reproduced independent slots unnecessarily waiting on an exclusive parent-room lock. Shared room-read protection plus an exclusive slot lock now permits those independent transactions while preserving same-slot exclusion and room-disable exclusion. All three new cases and the full **23-case PostgreSQL booking class** passed, as did application/core Javadoc. The [dispatch diagnostic](evidence/pqc-dispatch-diagnostic/README.md) retains numeric before/after timings, observed waits and exact artifact inventories; it does not replace the required final full comparison.

## Signed-admission extension — 19 November 2026

This extension is local only. It adds an independent issuer, fixed-profile ML-DSA-65 hold permits, mutually authenticated and pinned service identities, nonrefundable approval accounting, atomic one-use redemption and receipt-first recovery. Neither normal executable exposes comparison-only algorithms or disabled budgets. No new GitHub release or portfolio deployment is part of this delivery.

The [admission contract](ADMISSION.md), [runtime and upgrade procedure](LOCAL_PQC_RUNTIME.md), [measurement method](PQC_MEASUREMENTS.md) and [precommitted workload](measurement/pqc-v0.2-plan.json) describe the boundaries. Existing-volume verification preserved V001/V002 and historical receipts, provisioned the isolated issuer role before V003/V004, and exercised a signed hold, cross-replica receipt recovery and cancellation.

The extension keeps physical offered-arrival latency separate from logical decision-time occupancy. Its security assertions and performance gates are independently reported. Shared-host performance observations can fail even when no duplicate or unauthorized write is observed. A failed gate is a result to inspect, not a reason to change the frozen threshold.

### Earlier fenced verification and comparison — archived

Final executable-code revision: `5674da5`; execution-input SHA-256: `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`. Later commits add documentation and recovery orchestration outside the measured execution-input set. The orchestration and loaded artifacts have their own provenance.

| Final observed check | Result |
| --- | --- |
| Fresh strict verification | 207 Java results; zero failures, errors or skips; 18 React tests; all 70 Gradle tasks executed in 10 minutes 35 seconds |
| Security rehearsal | 15 PASS; zero FAIL, ERROR or INCOMPLETE |
| Two-JVM admitted SQL race | 100 verified admissions; one committed reservation/redemption/receipt/event; 99 slot conflicts; zero database timeouts or invariant violations |
| Separate early rejections | 64; excluded from the 100 admitted actors |
| Same-grant replica race | Two admissions; one charge, one effect and one exact replay |
| Actual signed UI | 8/8 journeys, retries disabled; four desktop cases in 12.8 seconds and four mobile cases in 12.4 seconds |
| Corrected comparison assembly | All 15 arm/seed executions available; 49 PASS / 5 FAIL gates; no source drift |

Final review found one Important collection-boundary issue: client cancellation did not acknowledge completed server work. Measurement-only fences now drain both receiver handlers and the issuer, and reject stale fixture epochs before resets or clock changes. Real canceled-client/blocked-SQL and detached-mTLS-issuer regressions failed before the correction and passed afterward. The fresh whole suite above verifies that fix. [The review record](PQC_REVIEW.md) retains the finding, its scope and the deferred minor; there was no second reviewer or threshold tuning.

The primary corrected attempt preserved 14 completed arms and one empty PostgreSQL bootstrap ERROR. One prerequisite-only recovery was preregistered and then executed with unchanged measured code, plan and settings. The recovered arm's 94% quiet-headroom result remains FAIL. [The final evidence snapshot](evidence/pqc-admission-fenced/README.md) contains the original error, fourteen unchanged run records, the supplemental arm, public orchestration provenance and the explicit assembled result. This is not one uninterrupted run, and no performance outcome was retried.

The normal ML-DSA/budget-on treatment completed 200/200 benign intents per seed. Quiet-workspace success was 100%, 93% and 50%; benign p95 was 209.74 ms median [127.50–1061.10]. Two quiet gates failed, and its seed-three paired overhead was 941.41 ms against a 150 ms gate. The other failures were supplemental Ed25519/budget-off quiet success at 94% and ML-DSA/budget-off paired overhead at 495.39 ms. All five failures remain visible. These are shared-host end-to-end observations, not isolated algorithm costs or production capacity.

The approval budget reduced paired logical single-actor occupancy from 18–20 to four slot-minutes: 77.78–80%. All arms still allowed 200 holds from 100 valid actors. Three approvals for occupied slots also exhausted the budget before a free legitimate request in every budget-on repetition. Authority, abuse policy, legitimate-user cost and performance are separate conclusions.

The archived [49 PASS / 5 FAIL comparison capture](images/slotkeeper-pqc-comparison-fenced.png) and [fenced security capture](images/slotkeeper-pqc-security-fenced.png) belong to this source identity. [The method](PQC_MEASUREMENTS.md) and [median/range analysis](evidence/pqc-admission-fenced/comparison/analysis.md) give the full denominators and boundaries. Original v0.1.0 and pre-fence evidence remain unchanged below and in their own snapshots.

### Earlier canonical local main adoption — archived

The completed branch was integrated into local `main`, then the normal `up` command built and started the product at http://127.0.0.1:4190 against its existing database volume. V003/V004 were applied additively after issuer-role provisioning. All 22 earlier reservation IDs, 29 complete receipt rows, 48 complete event rows and the eight original private configuration values survived. No history reset or credential rotation was used.

A new signed hold returned 201 on the first receiver. The independent second Docker receiver returned 200 for the exact authorized receipt; cancellation followed. SQL scoped to that booking counted one grant, redemption, reservation and receipt, plus two events. Read-only receiver mounts excluded the issuer private key. The issuer role could not read/write bookings or directly update the clock; its bounded clock function remained executable. The temporary secondary receiver was stopped after the proof, leaving the normal product, issuer and database running.

[Exact adoption observations and inventory](evidence/pqc-admission-local-adoption/README.md) distinguish this verification from the timed comparison. Git's LF checkout changed only CRLF bytes in five non-Java execution inputs: 256 inputs remain byte-identical and all 261 have identical Git-normalized contents. The measured input hash remains `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`; the canonical exact-byte hash is `31ada5cdcee03d1bf1ccaa07e8d5b6c6e9698bb32115e993518e9597e32a221e`. No timed result was rerun or reassigned to that new byte identity. Both actual manifests and the five differences remain inspectable.

All 159 current evidence inventory entries and 261 canonical execution inputs matched their exact hashes. Public-file inspection found no occurrence of the ten actual generated runtime password values. Original pre-fence exports and the frozen workload bytes remained unchanged. No GitHub push, release or portfolio deployment occurred in this milestone.

### Earlier pre-fence security and browser verification

The final security command at code revision `a5484f5` reran all 70 Gradle tasks in 11 minutes 33 seconds, with build-cache reuse disabled for the verification run. All 38 JUnit XML files were freshly written: **201 Java results, zero failures, errors or skips**, plus **18 passing React tests**. Formatting, strict dependency verification, Javadoc, dependency/architecture checks and the core coverage gate passed.

The complete security catalog reports **15 PASS, zero FAIL, ERROR or INCOMPLETE**. The strict-profile category includes 23 actual cases. Its execution-input SHA-256 is `4d64462bd3db7110408c46b36ba7e06bceb6e8f44eaba17c6a90b26e2ec1ae4c`.

In the admitted same-slot race, 100 verified grants reached the booking decision across two overlapping native workers, with six peak observed SQL waiters. There was one reservation, receipt, redemption and event, 99 slot conflicts, zero SQL timeouts and zero queried invariant violations. The separate 46 early rejections are not counted among those 100 admissions. The same-grant replica race recorded two admitted attempts, one charge, one replay and one committed effect.

Trust replacement uses actual independent cryptographic verifier workers. It shows old in-memory trust surviving file replacement, then rejection of the removed key and acceptance of the new key after those workers restart. It does not exercise a complete HTTP writer-drain orchestration or prove instantaneous revocation of in-flight writes.

The subsequent `pqc-browser` command passed all eight actual Chromium journeys against independent signed fixtures: four desktop cases in 14.5 seconds and four mobile cases in 13.1 seconds, with retries disabled. Member booking/cancellation, room administration, stale-slot conflict and per-workspace roles all used the normal UI and actual session/CSRF login. Each viewport received a fresh disposable dataset so one viewport's nonrefundable approvals did not contaminate the other. Persistent local history was not reset.

The original pre-fence [security report](evidence/pqc-admission/security/report.html) and [browser record](evidence/pqc-admission/browser/report.json) retain these observations. Common image filenames can be refreshed by later verified runs; this section's source identity is the original typed export.

### Frozen comparison and evidence delivery

**Post-review qualification:** this original collection did not establish server completion at its dataset boundaries. Its observations remain unchanged, while server-state attribution and independence require the corrected collector. [The review record](PQC_REVIEW.md) tracks the Important fix and new verification. This section is a historical pre-fence result.

The full repeated comparison completed all 15 arm executions at the same execution-input hash, with source drift false and no collection errors. It retained **50 PASS / 4 FAIL** acceptance gates, so the comparison's overall result remains FAIL. The three failed quiet-headroom observations were ML-DSA/budget-off at 92% and 69%, and Ed25519/budget-on at 63%. The fourth failure was a 1242.95 ms ML-DSA/budget-off paired benign p95 overhead against the fixed 150 ms gate.

The normal ML-DSA/budget-on treatment met every applicable gate in all three seeds: 200/200 benign and 100/100 quiet-stressed successes each time, benign p95 median 150.06 ms [128.21–240.94], and four logical unconfirmed slot-minutes against the paired historical 18. The 77.78% occupancy reduction is a policy observation under the declared decision-time workload. Every arm still reached 200 simultaneous valid-actor holds. Three occupied-slot approvals exhausted the budget before a genuinely free request in all budget-on repetitions.

[Original typed exports and portable snapshot](evidence/pqc-admission/README.md), [all repetitions and ranges](evidence/pqc-admission/comparison/analysis.md), and [the method](PQC_MEASUREMENTS.md) preserve these costs and failed gates. The earlier pilot, with two setup errors, is included separately. No selective replacement of pilot arms or post-observation threshold adjustment was used. The [original FAIL-marked HTML](evidence/pqc-admission/comparison/report.html) belongs to this pre-fence collection; the separately archived fenced PNG belongs to the later 49/5 collection.

### Execution decisions and their costs

1. The post-lock expiry regression uses an observed SQL wait barrier followed by an owner-only decision-clock advance. This makes the invariant deterministic under host/VM timing faults. Its cost is scope: it proves a decision-time boundary, not physical elapsed-time expiry.
2. The functional raw-rate test establishes a pinned TLS health connection before its stress phase. Its cost is that this case does not establish cold-start availability; physical workload timing remains separate.
3. An unchanged successful full-suite run was consumed directly for an intermediate task ledger entry rather than repeated solely for bookkeeping. Its cost would be invalid evidence if executable inputs changed before that commit; they did not. The final security command independently reruns verification.
4. A rolled-back PostgreSQL `55P03` lock timeout is counted as a technical rejection, separately from a slot conflict. Its cost is that security correctness does not imply all 100 admitted callers received a business response. Availability remains separately gated.
5. The setup owner received a bounded two-connection pool after actual backend-reuse and source-identity regressions failed. The complete unchanged comparison is repeated while preserving its earlier pilot. The cost is extra runtime and a continuing shared-host limitation; selectively replacing failed arms would give weaker evidence. No machine TCP setting or product policy was changed.
6. Production capacity and algorithm-only causation remain outside this shared-host comparison. The cost is that the results cannot establish isolated cryptographic/server capacity or a production SLA.
7. The trust-cutover proof is bounded to independent cryptographic verifier processes. Complete HTTP writer-drain orchestration remains operational work. The cost is the absence of automated evidence that every in-flight HTTP writer was revoked.
8. FIPS validation, post-quantum transport and universal bot detection are outside application-permit scope. The cost is residual classical-channel compromise and many-account inventory abuse.
9. The exact historical executable is an external, SHA-pinned local prerequisite. The cost is that a new clone cannot reproduce the identical five-arm experiment without obtaining those binary bytes.
10. One supplemental recovery was allowed only for an empty prerequisite failure, under a [rule committed before evaluation](reproduction/2026-11-19-prerequisite-recovery.md), with unchanged measured source and frozen workload. The original ERROR and every supplemental outcome remain visible. The cost is extra time/order/host variability; the assembly must not be described as one uninterrupted collection.

The original v0.1.0 delivery record below is retained as history; its publication statements describe that earlier local delivery point.

---

## Original v0.1.0 delivery

**Target release:** v0.1.0, 18 November 2026.
**Status:** local v0.1.0 complete. The clean-checkout rehearsal, normal launch and browser verification passed.

The deliverable is an English room-reservation product and an inspectable local security reference. Public GitHub publication, an internet-facing deployment and portfolio publication are outside this delivery. This record distinguishes development checks from the final release gate.

## Observed development checks

| Check | Observed result before the final rehearsal |
| --- | --- |
| Framework-free domain | 40 tests; line and branch coverage gates passed |
| Application unit and architecture checks | 5 tests passed |
| Actual PostgreSQL and HTTP integration | 36 tests passed, including eight durable-clock checks and repeated lock-wait expiry checks |
| Rehearsal/exporter and teaching fixture | 36 tests passed, including bounded HTTP work and failure accounting |
| React behavior | 18 tests passed |
| Actual packaged-app browser journeys | 8/8 passed: member, room admin, stale-slot conflict and per-workspace roles, each on desktop and mobile |
| Mocked PowerShell launcher boundaries | 14/14 passed without real Docker commands |
| Packaged product and distribution builds | Passed on Java 21 and Node 24 |

The final release section below records the fresh locked command, exact source revision, observed test totals and actual rehearsal directory. Earlier checks are retained as development history.

## Meaningful faults found and corrected

- A foreign workspace could allocate a rate bucket before authorization. Admission now resolves current scoped membership first; a regression exercises the rejected request and unchanged bucket inventory.
- A cold authentication provider can call password encoding to build a dummy hash. Both encoding and matching now share the four-job per-process Argon2 budget; the regression uses the actual cold provider.
- Transaction creation and transaction-deadline failures originally reached an incorrect generic error path. Bounded dependency failures now produce safe service-unavailable problems rather than exposing infrastructure details.
- An expiry worker acquired slot and room-related locks in the opposite order from booking. It now locks the room first and skips busy rows; the competing-room regression first reproduced the timeout and then passed.
- Real browser runs exposed backward database wall-clock observations, including a transition observed 2.250273 seconds before its reservation creation. The exact host-clock cause was not established. A durable, nondecreasing booking timeline now preserves the domain guard without pretending that a regressed wall clock measures physical elapsed time. [ADR 0005](decisions/0005-durable-booking-time.md) explains the implementation and limits.
- The initial internal-only Docker bridge did not forward the configured loopback ports on the observed Docker Desktop host. Owned containers/networks were recreated with separate ordinary bridges while retaining the database volume. The final design makes no outbound-network sandbox claim.
- Launcher review found unlabeled exact-name resource collisions, incomplete startup cleanup and inherited Compose interpolation values. Ownership checks, cleanup scope and controlled child-process values now cover those cases; mocked regressions preserve the original failure when cleanup also fails.

## First complete rehearsal attempt

At source revision `b9ad653f9abcbcfafcdac1d68ac2168c4b69e6b3`, the clean locked build passed: 115 Java tests, 18 React tests, documentation, architecture, coverage and formatting checks. The actual 100-attempt database exercise recorded two distinct JVM process IDs, one created reservation, 99 slot conflicts and one active assignment in 4.693 seconds.

The real HTTP rehearsal ran from `2026-11-18T13:12:16.946558900Z` to `2026-11-18T13:14:22.265114800Z`: **14 PASS, 0 FAIL, 0 INCOMPLETE, 1 ERROR**. A11 received 48 responses and 82 transport errors; it did not pass. All other cases, including real expiry, stale cancellation, teaching positive control, shared sessions and independent database invariants/permissions passed. The failed run is retained locally under `artifacts/rehearsal/20261118T131216758Z/`.

A11 had released 130 HTTP operations together against a product configured for at most 100 connections, after the separate contention clients had already used keep-alive connections. The revised rate-policy exercise keeps all 130 attempts while bounding in-flight operations at eight. The explicit budget and all failed attempts remain visible in reports. A12 retains its separate 100-operation HTTP start barrier and independent two-JVM database proof. No server rate, connection or quota limit was raised to make the test pass.

The new regression checks that a gated batch fills but never exceeds its eight-operation budget, submits all 130 indices exactly once and retains two injected failures. A separate configuration change makes PostgreSQL/process integration tests always execute rather than restoring observations from Gradle's task cache. The resulting release gate required a fresh, complete rehearsal and a clean-start environment; its outcome is recorded below.

## Environment and reproducibility

Observed host: Windows, PowerShell 7.6.9, Docker Engine 29.8.1 through Docker Desktop, Docker Compose 5.5.1, Oracle JDK 21.0.7+8-LTS-245 and Node.js 24.14.0 / npm 11.9.0. Java 21 is selected process-locally; the machine default Java and global Docker configuration are unchanged. No NVM scripts are used.

The runtime image is Eclipse Temurin 21.0.13. Gradle 9.2.0, Spring Boot 4.1.2, PostgreSQL 18.7 and React 19.3.1 are pinned. Strict Gradle dependency verification, lockfiles, an npm lockfile and immutable container digests accompany the source. The official Gradle wrapper JAR SHA-256 is `423cb469ccc0ecc31f0e4e1c309976198ccb734cdcbb7029d4bda0f18f57e8d9`.

Windows PowerShell is the observed runtime path. The Bash launcher delegates to the same PowerShell entry point on Windows; native Linux execution and the prepared GitHub Actions workflow are not claimed as observed remote runs.

## Release verification procedure

Commit the intended source changes, then run from the repository root:

```powershell
pwsh -NoProfile -File ./slotkeeper.ps1 rehearse
```

The command rejects a dirty source tree for revision-matched rehearsal. It runs strict clean Java/PostgreSQL/frontend verification, launcher regressions and formatting checks; obtains fresh two-JVM contention evidence; builds the product; starts the owned second app and teaching target; exports every required scenario; and stops those two secondary services even on failure. The normal product and persistent database remain available.

The separate browser command is:

```powershell
cd web
npx --no-install playwright test
```

Its eight observed journeys were run against the packaged local product. They consume real synthetic fixture allowances and create retained booking/room history; they are not stateless requests.

## Screenshots and evidence boundaries

`docs/images/slotkeeper-desktop.png` and `slotkeeper-mobile.png` are actual Chromium captures of Riley holding a Studio North room on the running application. The holds were released after capture. They are not generated mockups; credentials, cookies and traces were not exported.

The [complete report snapshot](evidence/v0.1.0/README.md) and `docs/images/slotkeeper-report.png` come from the successful actual run recorded below. Reports record observations, not a security certification. The independent two-process database exercise runs below HTTP admission; rate-limited HTTP requests cannot replace its contention evidence. Report hashes detect changed bytes and do not attest to authorship or host integrity.

## Local state and explicit limits

The new repository is separate from the private messaging-service checkout. Existing sites, other repositories and unrelated Docker workloads were preserved. Launcher shutdown retains Slotkeeper's own persistent database volume and does not prune shared Docker state.

The public fixture password is deliberately local-only. There is no real-user onboarding, TLS deployment, OIDC, payment, notification, backup/HA or production throughput claim. The teaching fixture is an independent artifact on a separate network, with no product database credentials, shared volume or normal application dependency.

## Final local v0.1.0 observation

**Tested executable-code revision:** `44a4caff44eb14424957ce51ae21bbc153fcf25f`. The later release commit changes only documentation, images, evidence and completion metadata; the report retains the code revision actually exercised.

A fresh local Git clone began without a private runtime configuration, product containers or a database volume. The single PowerShell `rehearse` command generated local ownership/credentials, completed the strict build in **4 minutes 17 seconds**, initialized the empty PostgreSQL database, applied V001 and V002, seeded synthetic accounts and started both apps plus the separate teaching process. The normal `up` command subsequently succeeded from the canonical checkout using that verified local environment. Earlier development data was retained separately.

| Observed check | Result |
| --- | --- |
| Java tests | 117 passed; 0 failures, errors or skips |
| Actual PostgreSQL/HTTP subset | 36 passed; always executed, not restored from a task cache |
| React behavior | 18 passed |
| Packaged desktop/mobile browser | 8 passed in 24.1 seconds, retries disabled |
| Mocked launcher boundaries | 14 passed; no real Docker invocation by that harness |
| Formatting, Javadoc, architecture, locked resolution and core coverage | Passed |
| Complete real rehearsal | 15 PASS; 0 FAIL, ERROR or INCOMPLETE |

Core coverage was **302/319 lines (94.67%)** and **131/140 branches (93.57%)**. Unchanged unit-test outputs may use Gradle's build cache; actual PostgreSQL/process integration observations always execute.

The rehearsal ran from `2026-11-18T13:25:45.965690Z` to `2026-11-18T13:27:49.582507600Z` and exported to `artifacts/rehearsal/20261118T132545704Z/` in the clean checkout. [Original exports and the complete snapshot inventory](evidence/v0.1.0/README.md) are included for inspection. The raw independent contention artifact matches the same source revision, records two distinct JVM PIDs, all 100 attempts, one creation, 99 slot conflicts and one active assignment; its recorded duration is 5,360 milliseconds.

A11 received all 130 responses with at most eight operations in flight: **73 rate rejections, zero transport failures**. A12's separate HTTP burst recorded **1 creation, 50 slot conflicts, 38 quota rejections and 11 rate rejections**. These classifications remain distinct from the database proof. S02's seven invariant-violation counters were all zero; runtime event-update, event-delete and schema-create permissions were false; the transaction was read-only.

The second app and teaching process were stopped automatically after rehearsal. Actual desktop/mobile captures were taken against this verified environment and their temporary holds released. The standalone report was rendered from its hash-checked original HTML. The normal product image includes the packaged React assets and excludes teaching/verifier classes and artifacts. Exact generated runtime passwords were checked against tracked public source and evidence without exporting them.

Focused review of authority, transactions/clock behavior, resource controls, launcher ownership and evidence handling found no remaining Important or Critical findings after the documented fixes. This is a bounded review of the reference implementation, not a certification. The prepared workflow and native Linux launch are not described as observed remote runs.

The local release uses an authentic Git history and a local `v0.1.0` tag. No public repository or site was published in this delivery.
