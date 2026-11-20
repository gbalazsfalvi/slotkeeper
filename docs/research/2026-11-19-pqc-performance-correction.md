# Correcting the signed-admission performance failures

## Current observed result

The current exact input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290` passed 232 Java, 18 React, 15 security and eight browser checks. Its latest complete frozen-workload comparison retained **48 PASS / 6 FAIL**, with **15 PASS**, all fifteen scheduled combinations retained and no source drift. [Original exports and exact failed gates](../evidence/pqc-timed-driver-complete-performance/README.md). Performance acceptance and canonical main adoption remain open; functional success does not override this failure.

The original connection storms, lifecycle race, unnecessary cross-slot room serialization, [two serial transaction setup statements](2026-11-20-transaction-setup-correction.md) and [idle retry-worker starvation](../evidence/pqc-load-driver-diagnostic/README.md) have separate native or real-HTTP regressions. The last mechanism led to the disclosed bounded ready-attempt client model, preserving sixteen workers, 512 admitted offers and every original offered deadline/retry/gate. The [scoped review](../PQC_TIMED_DRIVER_REVIEW.md) required offered-to-completion logical occupancy to include first-dispatch waiting; its Important fix was observed RED then GREEN and rerun in whole verification.

The first same-input timed-client collection remains [49 PASS / 1 FAIL / 4 INCOMPLETE](../evidence/pqc-timed-driver-performance/README.md). After its actual PostgreSQL-bootstrap ERROR and exactly two successful fresh database checks, one complete replacement was declared and retained without a source or setting change. The valid 293.9637 ms earlier latency failure remains. No further unchanged acceptance repetition was run. A [separate selected wait diagnostic](../evidence/pqc-timed-driver-wait-diagnostic/README.md) examines current database states and owned-process JFR; observation overhead, short-wait visibility and lack of historical request correlation limit attribution. Its outcome never replaces a gate.

All original thresholds, resources, offered schedules, cryptographic profiles, acknowledgements and server/epoch fences remain binding. Shared-host load was observed rather than reserved or established equal. Stage means and distinct p95 distributions cannot be added, and no single stage explains every historical tail. Neither the earlier pre-review 54/54 nor any selected diagnostic establishes stable acceptance for this current input, production capacity or isolated cryptographic cost.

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

## The first complete correction still had two failing gates

The first complete correction repetition (`20261119T145230Z-85899708`, input SHA-256 `aab58481234c4c2f4917490b278477574fe8def708df368bcf6ada2fe5e15fe8`) completed all fifteen arm/seed executions with no input drift. It had **52 PASS / 2 FAIL** gates. The five originally failing arm/seed/gate combinations passed in this repetition, but that alone was not sufficient: the whole collection still failed.

| Seed | Arm | Gate | Observation | Unchanged threshold |
| --- | --- | --- | --- | --- |
| 2026111901 | Ed25519, budget on | Benign false-positive rate | 3/200 missed the offered deadline; 1.5% | Strictly below 1% |
| 2026111901 | ML-DSA-65, budget off | Paired benign p95 overhead | 347.4425 ms | At most 150 ms |

All two hundred booking-stage calls eventually completed in the first failing benign cohort, but a late server completion does not turn a missed client deadline into success. Neither failure was excluded or selectively recovered. Fresh verification at the same input identity had passed 218 Java results, 18 React tests, fifteen security categories and eight browser journeys; those functional/security results do not override performance gates.

## A second unnecessary serialization boundary

The booking adapter also requested `FOR UPDATE` on both the slot row and its parent room. Consequently a paused transaction for one slot prevented another transaction from even locking a different slot in that room. Protecting the room's enabled state is necessary; making independent times mutually exclusive is not.

An actual-PostgreSQL regression paused the first transaction after locking its slot and observed the second transaction waiting for a lock on an unrelated slot in the same room. It failed on that observed lock wait, rather than on a guessed performance limit. The correction uses **`FOR SHARE OF r` plus `FOR UPDATE OF s`**. A shared room lock still conflicts with ordinary non-key updates of `enabled`; a key-only lock would not provide that protection. See PostgreSQL's [row-lock conflict rules](https://www.postgresql.org/docs/18/explicit-locking.html#LOCKING-ROWS).

Three real database cases establish the intended behavior: different slots finish independently; a same-slot competitor still waits; and a room-disable update still waits, then causes a later hold to fail with no partial reservation or redemption. The full PostgreSQL booking class passed **23/23**, including the existing real concurrency, rollback and post-lock expiry cases. Its adapters now borrow one explicitly closed per-case clock, matching normal product ownership and avoiding idle pools surviving repeated test cases.

This changes no approval rule, signature algorithm, SQL privilege, resource limit, lock timeout, post-lock time check or atomic replay/redemption boundary. Expiry and administration retain their existing locking behavior.

## Measuring dispatch separately from one HTTP attempt

Private diagnostic copies of the load and browser-actor classes added numeric timestamps around dispatch and HTTP attempts; the measured sources were not changed. The same three child processes were profiled with JFR, and a bounded observer sampled active PostgreSQL wait categories every 100 ms. Raw recordings remain private because they can include JVM environment data. The public [typed diagnostic pair and artifact inventories](../evidence/pqc-dispatch-diagnostic/README.md) contain no sessions, permits, credentials or process logs.

In the before Ed25519/budget-on pressure diagnostic, all hundred quiet intents succeeded, but end-to-end p95 was **3469.44 ms**, dispatch-lateness p95 **3172.37 ms**, and individual-attempt p95 **210.40 ms**. Forty-eight quiet intents began over a second after their offered arrival. The slowest intent took 3851.97 ms, approximately 3326.95 ms before dispatch and 525.04 ms afterward. Separate percentile distributions must not be added; the per-intent records provide that example directly. These observations establish client-side queue amplification in this diagnostic.

After the room-lock correction, the selected pressure diagnostic observed **100/100 successes**, **83.56 ms** end-to-end p95, **1.61 ms** dispatch-lateness p95 and **82.50 ms** individual-attempt p95. No room-lock wait was sampled afterward; a 100 ms sampler cannot prove that every shorter wait disappeared. Only the application JAR differed among one hundred child-classpath JARs, and all eleven diagnostic parent-class hashes matched. Both observers reported zero errors.

The pair is sequential, instrumented and selected, so it is not acceptance evidence or a complete causal decomposition of the historical failures. Its benign p95 was 135.58 ms before and 151.95 ms afterward: there is no blanket claim that every cohort became faster. The historical failed cohorts lack these complete dispatch timelines, so their individual delays cannot be uniquely reconstructed. Client queueing, retries, service contention and shared-host scheduling are distinct contributors; cryptographic stage averages alone do not explain them.

At that diagnostic stage, the blocking driver had sixteen workers, a 512-position queue and identical offered arrivals, deadlines and retry rules. No queue lateness is subtracted, no separate privileged quiet-worker pool is added, and no performance outcome is retried in isolation. The then-pending duty was a complete fifteen-arm collection at its actual source identity; subsequent inputs and model qualifications are reported above.

## Pre-review complete comparison - retained 54/54

The [final complete collection](../evidence/pqc-admission-performance/README.md) passed **54/54 gates**, with all fifteen executions, no source drift and input `aa7085adeab6d06a2b164375e414446511a6b91f992f28ceb02ea8bc70cd2db0`. The frozen workload remains `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. Fresh verification passed 221 Java results, 18 React tests, fifteen security categories and eight actual browser journeys under that same input identity.

| Seed | Arm | Originally failed gate | Original observation | Final observation | Unchanged threshold |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML-DSA-65, budget on | QUIET_WORKSPACE_HEADROOM | 93.00% | 100.00% | 95.00% |
| 2026111903 | Ed25519, budget off | QUIET_WORKSPACE_HEADROOM | 94.00% | 100.00% | 95.00% |
| 2026111903 | ML-DSA-65, budget on | QUIET_WORKSPACE_HEADROOM | 50.00% | 100.00% | 95.00% |
| 2026111903 | ML-DSA-65, budget off | ML_DSA_LATENCY_OVERHEAD | 495.39 ms | 9.94 ms | 150.00 ms |
| 2026111903 | ML-DSA-65, budget on | ML_DSA_LATENCY_OVERHEAD | 941.41 ms | 8.76 ms | 150.00 ms |

The first correction's additional two failed gates are also preserved in the snapshot; they were not selectively rerun. The final fifteen-arm repetition was performed after the demonstrated room-lock correction and its regressions, using the original load driver and resources. This is evidence that the final implementation met this declared local experiment. It does not prove a unique historical per-request cause or future production latency, and it does not convert policy-based occupancy reduction into a cryptographic anti-bot claim.

## Post-review residual result on 20 November

The Important lazy-startup/shutdown race found in review was reproduced against an actual PostgreSQL backend: one survived closure before the correction, where zero was required. The terminal shutdown flag and shared/exclusive lifecycle coordination close that ordering without dropping either concurrent observation position. All nineteen clock cases, then fresh whole verification (223 Java results, 18 React tests and 15 security categories) and eight actual browser cases passed under input `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`.

The first complete post-review collection was interrupted by overnight host suspension during fixture startup: its ERROR retains 13 completed executions, two prerequisite failures and 46 PASS / 8 INCOMPLETE gates. The [preregistered complete replacement](../measurement/2026-11-20-complete-performance-repetition.md) completed all fifteen executions at unchanged source/resources/thresholds, but finished **45 PASS / 9 FAIL**. [Original exports and every failed gate](../evidence/pqc-admission-performance-residual/README.md) preserve this result. The pre-review 54/54 observation above remains historical evidence for its own input, not proof of the modified implementation's performance acceptance.

The owner confirmed concurrent intensive development tasks. A selected Ed25519/budget-on seed 2026111901 profile completed 100/100 quiet intents, but end-to-end p95 remained 2959.2083 ms. Dispatch-lateness p95 was 2854.5003 ms; individual-attempt p95 was 179.4187 ms. These distributions cannot be added. All 100 child-classpath JAR hashes are recorded. Numeric-only JFR observations found machine CPU mean84.6013% over 15 driver phase samples, maximum 100%; the windows include untimed preparation. The largest sampled GC pause was 22.009301 ms. The 100 ms database sampler observed no blocked room/slot lock, with limited visibility of short waits.

This demonstrates queue amplification in the selected diagnostic and documents a shared-host capacity limitation. It does not isolate a unique cause of each historical request or prove sufficient production capacity. No speculative product change was made in response to noisy timing. The [host-readiness condition](../measurement/2026-11-20-host-readiness-repetition.md) permits at most one further complete repetition after independently observed available capacity; its bounded observation is `NOT_READY`. Performance closeout and canonical adoption remain pending. No unrelated workload was stopped and no threshold, affinity, power policy or resource ceiling was adjusted.
