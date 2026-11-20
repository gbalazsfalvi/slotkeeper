# Slotkeeper PQC Performance Correction Plan

> **For agentic workers:** Use superpowers:executing-plans for continuous local implementation, with one fresh final review. Steps use checkbox syntax for tracking.

**Goal:** Explain and correct the five recorded performance failures without relaxing any frozen gate, weakening a security control or publishing remotely.

**Architecture:** Keep durable decision-time observations independent of booking transactions. Replace per-observation PostgreSQL handshakes with an owned, bounded two-connection clock pool, and make ownership/closure explicit. Preserve the isolated issuer, fixed signed-permit protocol, replay transactions and existing measurement completion fences.

**Tech stack:** Existing Java 21, pinned HikariCP, Spring Boot, PostgreSQL, Gradle, native process harness and React.

**Spec:** The owner's current correction request, [signed-admission design](../specs/2026-11-18-slotkeeper-pqc-admission-design.md), [frozen workload](../../measurement/pqc-v0.2-plan.json) and [recorded five failures](../../PQC_MEASUREMENTS.md#fenced-collection--final-local-observations).

## Global constraints

- Work and commits stay local. Keep the running canonical product and unrelated processes/containers intact during investigation.
- Frozen workload SHA-256 remains `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`: identical three seeds, five arms, arrivals, warmup, 16 load workers, 512 queue positions, five-second offered deadline, two-second attempt/issuer bounds and resource settings.
- Preserve all original observations, including the 49 PASS / 5 FAIL assembly, prerequisite error and qualified earlier exports. Diagnostic probes are not acceptance measurements.
- Gates remain zero invariant violations, benign FPR strictly below 1%, quiet success at least 95% of control, occupancy reduction at least 50%, and paired ML-DSA p95 overhead at most 150 ms in both budget settings.
- No unsigned product mode, weaker algorithm/budget, borrowed workspace capacity, extra crypto positions, longer request deadline, OS tuning, unrelated shutdown or volume cleanup.
- Clock observations still commit independently, use a post-lock database observation, never fall back to stale/wall time, and admit at most two concurrent clock connections per clock instance.
- Never edit committed Flyway migrations. Use meaningful English Javadoc, constructor injection and actual PostgreSQL regressions.

## Investigation already observed

The original default ML-DSA/budget-on seed-three benign p95 was 1061.101 ms. Its signing stage averaged 2.078 ms; receiver booking stages averaged approximately 141.5 ms, with further waiting/retries outside them. The three failed quiet cohorts had no zero-attempt samples, so the available samples alone do not prove that the generator queue caused every failure.

`DatabaseTime.now()` currently opens and authenticates a new physical PostgreSQL connection on every observation. It is correctly independent of the business transaction, but the connection itself is not reused. This is a concrete avoidable cost on every successful booking, including work performed while room locks are held. Its causal effect must be checked with backend observations and unchanged before/after workloads, not inferred from algorithm names.

## Review focus

1. A primary pool with one occupied connection must not deadlock the independent clock; run the real existing occupied-primary regression.
2. Reused clock connections must commit before returning, survive business rollback and keep post-lock expiry checks; run the existing clock/expiry native regressions.
3. Closing an adapter must release its own clock but leave a supplied shared clock usable; pin both ownership cases with actual PostgreSQL tests.
4. Closed or unavailable clocks must reject safely rather than return cached time; pin close and permission-failure behavior.
5. Every old/new seed and failure must remain inspectable. New performance evidence must come from a complete unchanged five-arm run, with real server acknowledgements and no selective performance recovery.
6. Distinct slots in one room may share room-read protection, but the same slot must remain exclusive and an update of the room's enabled state must conflict until the booking transaction finishes. Test all three cases against PostgreSQL; do not replace the room lock with an unlocked read or key-only protection.

## Task 1: Reuse bounded clock connections and own their lifecycle

**Files:**
- Modify: `application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/DatabaseTime.java`
- Modify: `application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/JdbcBookingUnitOfWork.java`
- Modify: `application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/JdbcBookingQueries.java`
- Modify: `application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/ExpiryWorker.java`
- Modify: `application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/DemoSeed.java`
- Modify: `application/src/main/java/io/github/gbalazsfalvi/slotkeeper/config/ProductConfiguration.java`
- Test: `application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/DatabaseTimeTest.java`
- Modify test ownership where necessary: `application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/TestPermits.java` and existing fixtures that construct short-lived clocks.

**Interfaces:**
- Consumes: existing `DatabaseTime(DataSource)` and `Instant now()`; existing supplied-clock adapter constructors.
- Produces: `DatabaseTime implements AutoCloseable` with `void close()`; the three standalone adapters also close only clocks created by their one-argument/convenience constructors. Supplied clocks remain owned by their caller. Spring owns the shared product clock bean.

- [x] Add `repeatedClockObservationsReuseAtMostTwoDatabaseBackends`: a test-only PostgreSQL trigger records `pg_backend_pid()` for 40 real clock updates. Assert 40 observations, nondecreasing returned instants and at most two distinct backends.
- [x] Run `./gradlew.bat :application:integrationTest --tests '*DatabaseTimeTest.repeatedClockObservationsReuseAtMostTwoDatabaseBackends' --no-parallel --max-workers=1 --console=plain`. Observed RED: 40 physical backends exceed two.
- [x] Add actual lifecycle regressions: closed clock rejects with SERVICE_UNAVAILABLE; owned adapter closure releases its clock connection; closing adapters with a supplied clock leaves that clock usable.
- [x] Replace the clock's unpooled factory with a separate lazy Hikari source: maximum two, minimum idle zero, three-second connection budget, existing JDBC/query bounds and independent autocommit completion. Keep the existing two-position semaphore and safe error mapping.
- [x] Implement explicit clock/adapter ownership and close temporary seed/test clocks. Make the shared Spring clock destruction explicit.
- [x] Run the full `*DatabaseTimeTest` native class. Observed GREEN: 17 results, no failures/errors/skips; Javadoc passed.
- [x] Commit the correction and record the original failing backend count and passing ownership/clock results.

## Task 2: Verify causal improvement and repeat the frozen comparison

**Files:**
- Diagnostic outputs: ignored `.local/` only.
- Original/current harness: `measurement/src/main/java/io/github/gbalazsfalvi/slotkeeper/measurement/` remains subject to its existing contracts; no speculative queue or policy changes.
- New evidence: fresh `artifacts/pqc-security/`, `artifacts/pqc-browser/` and `artifacts/pqc-measurements/` directories.

**Interfaces:**
- Consumes: Task 1's corrected product and the unchanged frozen harness interfaces.
- Produces: exact source-identified full verification, browser results and all fifteen new arm/seed observations, including every failed/incomplete outcome.

- [x] Compare original per-cohort terminal results, attempts, latency, ledger/sign/verify/booking observations and original private process diagnostics. Record what is established and what remains unproven.
- [x] Use retained, clearly labeled diagnostic runs to compare the clock/backend effect; do not promote selected diagnostic runs to acceptance evidence.
- [x] Reproduce the newly observed test-owner connection storm in `HttpSecurityTest.fixtureOwnerQueriesReuseAtMostTwoDatabaseBackends`: observed RED with 41 distinct backends.
- [x] Add test-only `application/src/test/java/io/github/gbalazsfalvi/slotkeeper/support/FixtureOwners.java` with an owned, two-connection Hikari factory. Use it for the repeated owner setup in `HttpSecurityTest`, `PqcSecurityRehearsalTest`, `DatabaseTimeTest` and `PostgresBookingTest`; close owners before their containers. Observed GREEN with two owner backends, all 15 HTTP cases and Spotless passed. Unpooled runtime/URL-specific coverage and all assertions remain.
- [x] Pin the last short-lived clock caller in `measurement/.../FixtureDatabase.java`: `FixtureConnectionReuseTest.temporaryClockObservationsDoNotRetainConnectionPools` observed RED with 40 residual backends, then GREEN with zero after try-with-resources in `FixtureDatabase.time()`. Both native fixture-connection cases and Spotless passed. No physical workload or gate changes.
- [x] Run `./slotkeeper.ps1 pqc-rehearse`: fresh 218 Java results, 18 React tests and 15 security categories PASS at source `aab58481234c4c2f4917490b278477574fe8def708df368bcf6ada2fe5e15fe8`. All 70 Gradle tasks executed; zero Java failures/errors/skips.
- [x] Run `./slotkeeper.ps1 pqc-browser`: eight actual desktop/mobile journeys PASS, retries disabled, same exact execution-input identity.
- [x] Retain the first complete correction run unchanged: `20261119T145230Z-85899708`, fifteen executions, 52 PASS / 2 FAIL, no source drift. The remaining failures are seed-one Ed25519/budget-on benign FPR 1.5% and ML-DSA/budget-off paired p95 overhead 347.4425 ms. These failures cannot be silently retried or excluded.
- [x] Run private JFR/active-wait/dispatch diagnostics without modifying measured sources. In the instrumented Ed25519 pressure cohort, p95 was 3469.44 ms, dispatch-lateness p95 3172.37 ms and individual-attempt p95 210.40 ms. Observed PostgreSQL room/slot lock waits establish actual contention, but not that room locks explain every historical tail. Keep driver scheduling and the frozen workload unchanged.
- [x] Reproduce unnecessary cross-slot serialization with a transaction paused while holding one slot. A second transaction for another slot must complete before the first is released. Separately prove same-slot exclusion and room-disable exclusion using observed PostgreSQL lock waits.
- [x] Use shared room-row protection plus exclusive slot-row protection, preserving current membership checks, post-lock time and atomic replay semantics. Retain the existing lock/query timeouts and all resource limits.
- [x] Repeat full fresh verification: 221 Java / 18 React / 15 security PASS, eight browser journeys PASS, and one complete unchanged fifteen-arm comparison with 54/54 gates PASS. Final input `aa7085adeab6d06a2b164375e414446511a6b91f992f28ceb02ea8bc70cd2db0`; earlier 49/5 and 52/2 collections and all four earlier full-verification attempts remain inspectable.
- [x] Run `./slotkeeper.ps1 pqc-measure` from the committed verified correction without other owned heavy work: 15 complete arms, source drift false, 54 PASS / zero FAIL at the original thresholds. The earlier complete 52/2 run remains unchanged in the snapshot; no performance arm was recovered in isolation.

## Task 3: Document, review and adopt locally

**Files:**
- Modify: `README.md`, `docs/PQC_MEASUREMENTS.md`, `docs/DELIVERY.md`, `docs/PQC_REVIEW.md`, `docs/evidence/README.md`.
- Create: a separately named evidence snapshot under `docs/evidence/` with original exporter bytes, analysis and byte inventories.
- Refresh actual report captures under `docs/images/` when the final collection is known.

**Interfaces:**
- Consumes: Task 2's source-identified observed results.
- Produces: truthful English cause/fix/before-after documentation and a verified normal local runtime on `main`.

- [x] Explain each original failed gate using supported evidence; distinguish connection churn, service contention, client queueing and shared-host variability without inventing causal traces.
- [x] Curate all final observations and retain original failed collections separately. Verify exact inventories, links, source identities and generated-private-value exclusion.
- [x] Request one fresh whole-change review with the five review-focus items. Fix Critical/Important findings through failing regressions and passing full verification; defer Minor findings explicitly. Do not request a second review.
- [ ] Integrate locally into canonical `main`, verify the normal launch and an actual signed hold/cross-receiver receipt/cancellation, and preserve existing database history, keys and configuration. Record any checkout line-ending qualification explicitly.
- [ ] Commit final local documentation and report actual outcomes, limits and any deferred minor. No GitHub push/release or website publication.

## Final review fix pass

- [x] Reproduce the Important lazy-pool initialization/shutdown overlap with an actual PostgreSQL backend audit: expected zero after closure, observed one. The separate two-position SQL case passed before the correction.
- [x] Coordinate admitted observations and shutdown with a shared lifecycle read guard, terminal shutdown-request flag and exclusive close guard. Preserve the semaphore, connection/query bounds, startup laziness and both concurrent SQL positions. Full clock class: 19/19 and Javadoc PASS.
- [ ] Run a fresh whole verification (expected 223 Java cases), all eight browser cases and another complete unchanged fifteen-arm comparison under the post-review input identity. Retain the pre-review 54/54 evidence unchanged.
- [ ] Finish canonical main adoption and preservation checks. Record the one deferred test-resource Minor and all reviewer-declined judgments. Do not request a second review or publish remotely.

## Post-review residual investigation and external prerequisite

- [x] Fresh whole verification (223 Java results, 18 React tests and 15 security categories) PASS; actual browser8/8 PASS, retries disabled, unchanged post-review input E976.
- [x] Preserve the overnight ERROR46 PASS / 8 INCOMPLETE and the complete replacement45 PASS / 9 FAIL, all 15 executions, source drift false. No gate relaxation or selected recovery.
- [x] Run one diagnostic-only Ed25519/budget-on, seed 2026111901 profile after the full comparison:100/100 quiet, end-to-end p95 2959.2083 ms, separate dispatch 2854.5003 ms/attempt 179.4187 ms. Record100 child-classpath JAR hashes, numeric/method-only JFR and100 msSQLsampling; raw recordings stay private.
- [x] Record owner-confirmed concurrent development and the independently observed shared-host load. Keep every failure and the original resource ceilings. Do not change unrelated workloads or OS policy.
- [ ] Close performance acceptance with a complete unchanged collection after the preregistered external readiness condition is met. A bounded observation without readiness leaves this prerequisite open; no repeat-until-green selection.
- [ ] Finish canonical adoption/preservation after performance acceptance, then report final outcomes and the deferred Minor. Current main/runtime/history/material remain intact.


## Declared observed-load comparison and transaction setup correction

The additional complete E976 collection finished on 20 November with 49 PASS / 5 FAIL gates and all fifteen executions complete. It is retained in [observed-load evidence](../../evidence/pqc-observed-load-comparison/README.md). The [declared shared-host start](../../measurement/2026-11-20-observed-load-comparison.md) supersedes only the implementer-added quiet-start housekeeping prerequisite above. Every frozen acceptance gate remains binding; canonical adoption still requires a passing complete current-source collection.

- [x] Preserve all fifteen executions, exact exporter bytes and the actual numeric start point, without replacing the previous 45/9 or any older result.
- [x] Reproduce two setup JDBC statement executions per business transaction in a focused actual-PostgreSQL regression. Pin real 5-second lock and 10-second statement settings and restoration of distinct session defaults after both commit and rollback on the same backend.
- [x] Configure the same two local limits with one SQL statement. Keep the 15-second Spring transaction timeout, business authorization, locks, clock, replay, approval policy and all resources unchanged.
- [x] Pass the focused regression, existing PostgreSQL booking suite, formatting and Javadoc, then fresh whole verification and eight real browser journeys.
- [x] Declare and run exactly one complete frozen fifteen-arm comparison for the new input. Preserve every result; do not repeat the unchanged implementation until green. A removed serial setup execution is an established source-level improvement, not evidence of the unique cause of every historical tail.
- [ ] Curate the actual outcome, update the documentation and perform the already specified canonical preservation/adoption checks only after current-source performance acceptance.


## Final-source observed state — 20 November 2026

The one-statement regression and source371 verification/comparison are complete: 225 Java/eight browser cases passed, but its original full comparison remains 51 PASS / 3 FAIL. A separately specified, reviewed and tested bounded timed-client model then passed fresh 232 Java/43 XML, 18 React, 15 security and eight actual browser cases at final input A9. The new-model first collection retained 49 PASS / 1 FAIL / 4 INCOMPLETE. A predeclared complete replacement after its database-bootstrap ERROR retained 48 PASS / 6 FAIL, all fifteen executions complete. No threshold or offered deadline was relaxed. The source-specific evidence, selected diagnostic and current live documentation preserve every outcome. [Scheduling plan and current observations](2026-11-20-bounded-load-scheduling.md).

The current performance-acceptance and canonical-adoption checkboxes remain open. The failed source cannot inherit the pre-review 54/54 result or a selected diagnostic's successful requests. No further unchanged benchmark was run. The reused worktree and this plan's private workspace are retained for the unresolved investigation, rather than being removed as completed. All ten rulings/costs and the finite test-entrypoint cleanup Minor are recorded in docs/PQC_REVIEW.md. No remote publication or unrelated-resource operation occurred.
