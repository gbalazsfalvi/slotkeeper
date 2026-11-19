# Correcting the signed-admission performance failures

The original corrected collection had 49 PASS and five FAIL gates. The owner requested a real correction with the same thresholds. The [frozen experiment](../measurement/pqc-v0.2-plan.json) remains unchanged; this investigation does not increase resources, extend deadlines, remove late outcomes or alter approval/signature policy.

## What failed

| Seed | Arm | Failed gate | Original observation | Unchanged threshold |
| --- | --- | --- | --- | --- |
| 2026111902 | ML-DSA-65, budget on | Quiet workspace success | 93% | At least 95% of control |
| 2026111903 | Ed25519, budget off, supplemental | Quiet workspace success | 94% | At least 95% of control |
| 2026111903 | ML-DSA-65, budget on | Quiet workspace success | 50% | At least 95% of control |
| 2026111903 | ML-DSA-65, budget off | Paired benign p95 overhead | 495.39 ms | At most 150 ms |
| 2026111903 | ML-DSA-65, budget on | Paired benign p95 overhead | 941.41 ms | At most 150 ms |

These observations concern completed client intents, including retries and offered-arrival lateness. They do not mean signature verification accepted forged data. The raw records remain in the [original snapshot](../evidence/pqc-admission-fenced/README.md).

## A correct clock with an expensive connection lifecycle

`DatabaseTime.now()` already committed its observation independently of the business transaction. That property is necessary: a rolled-back booking must not rewind observed time, and a booking must not retain the global clock-row lock while it waits for another component.

However, the independent source was an unpooled `DriverManagerDataSource`. Each observation established and authenticated a fresh PostgreSQL connection. A fresh hold requests authoritative time after acquiring its booking locks, so that handshake also lengthened a room's serialized critical section. Current-session preparation and other clock consumers added further connection churn.

The failure was reproduced without relying on a noisy latency assertion. A test-only PostgreSQL trigger recorded the backend PID for 40 actual clock updates. The old implementation used **40 distinct backends**. The corrected implementation used **one**, while returning nondecreasing, independently committed times.

The correction owns a separate lazy Hikari pool with at most two connections and minimum idle zero. The existing fair two-position admission semaphore, three-second connection/query bounds and safe failure behavior remain. It never borrows a nested connection from the primary business pool, and it never caches a time value. The normal product shares one clock instance; Spring closes it on shutdown. Standalone adapters close only clocks they construct, and short-lived seed/test clocks release their pools explicitly.

Real PostgreSQL regressions cover a fully occupied one-connection primary pool, persistence across business rollback, monotonicity, revoked clock permission, a blocked clock row, closed clocks and owned/borrowed lifecycle boundaries. All 17 clock-class results passed after the original backend-reuse regression failed.

## The verification fixtures had a second connection storm

The full fresh verification exposed `CannotGetJdbcConnectionException` in the setup of `HttpSecurityTest.scopedRoleNeverBecomesAGlobalAdmin`, before its authorization assertion ran. Its cause chain ended in `java.net.BindException: Address already in use: getsockopt`; a Windows TCP endpoint-reuse event occurred during the same run. This was not relabeled as an authorization PASS or a failed cryptographic assertion.

The owner template in that fixture was also unpooled. Its direct calendar reset holds an outer room-query connection while issuing an insert for each slot. The default three-room, seven-day, sixteen-slots-per-day calendar has 336 such inserts; tests may retain additional rooms. Unlike `DemoSeed.populate`'s transaction-bound setup, that direct reset opened separate owner connections for its nested statements.

A second actual-PostgreSQL regression held one owner connection and ran forty nested owner queries. It reproduced **41 distinct backends**, then passed with **two** using a test-only owner pool. The four repeated native owner fixtures now use that bounded factory and close it before their containers. The two positions support one held blocker/query plus one nested setup/observer connection. Runtime-role, special-URL and real concurrency assertions remain unchanged. The complete HTTP class passed all 15 cases, including the original authorization case and the new owner-reuse regression.

This correction changes untimed test infrastructure. It adds no product privilege, assertion retry, skipped case or relaxed deadline, and changes no frozen measurement resource/workload setting. [Test-owner factory](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/support/FixtureOwners.java)

The final caller audit also covered the fixture's one-off logical-clock helper. After the clock became pool-backed, that helper had to close the pool it created. An actual PostgreSQL regression reproduced 40 residual clock backends after 40 observations, then observed zero after try-with-resources was added. The helper still performs the same independent update and returns the same authoritative time; no physical workload is changed. Both native fixture-connection tests passed. The earlier selected physical diagnostic does not invoke this logical-study helper.

## Controlled diagnostic and limits of attribution

The [selected before/after diagnostic](../evidence/pqc-clock-reuse-diagnostic/README.md) used the preserved original distribution and the corrected one. Only the application JAR differed; the other 99 artifact hashes matched. Both ran the original ML-DSA/budget-on seed-three physical workloads, including the same warmup and request/deadline settings.

The original distribution reproduced a benign p95 of 830.37 ms and 83/100 quiet successes under pressure. Reuse reduced benign p95 to 90.60 ms and observed 100/100 quiet successes. Mean benign booking-stage time fell from 88.50 to 24.63 ms; mean signing-stage time was 1.57 versus 1.48 ms. This supports connection lifecycle as a material avoidable cost; the implementation did not replace or weaken ML-DSA.

The diagnostic is one unrandomized before/after pair on a shared host. It is not the acceptance dataset, population confidence or an isolated cryptographic benchmark. Original terminal samples lack complete dispatch and packet timelines. No zero-attempt sample occurred in the three failed original quiet cohorts; that alone neither establishes nor excludes client-queue starvation. In both the original and corrected diagnostic, some one-attempt intents took longer than their configured attempt budget end to end, leaving client scheduling/queueing and deadline-enforcement scheduling relevant. Exact per-request causal decomposition is not established.

The correction removes the demonstrated handshake cost. The complete unchanged five-arm, three-seed comparison is still the gate for whether the requested five failures are corrected. Its eventual observations, including any remaining failure, must be recorded beside the original data rather than replacing it.
