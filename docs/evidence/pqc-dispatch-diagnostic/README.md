# Dispatch and room-lock diagnostic

This is **diagnostic evidence only**. It is one sequential, instrumented before/after pair, not a randomized acceptance collection, a pure algorithm benchmark or a production capacity claim. The original failed collections remain unchanged; the complete fifteen-arm comparison is the acceptance gate.

Both observations use Ed25519/budget-on, seed 2026111901, the same warmup, physical schedules, two-second attempts, five-second offered deadlines and bounded fixture resources. Three private fixture children run the original distribution. The driver uses separate copies of the original load/actor classes with bounded numeric dispatch/attempt timing added; it does not change arrival ordering, thread/queue limits, retry rules or deadline accounting. JFR profiling and a fixed-delay 100 ms PostgreSQL active-wait sampler add diagnostic overhead. This instrumentation does **not** enter either product executable or the frozen measurement driver.

| Cohort | Before successes | After successes | Before end-to-end p95 | After end-to-end p95 |
| --- | --- | --- | --- | --- |
| benign | 200/200 | 200/200 | 135.58 ms | 151.95 ms |
| quiet-control | 100/100 | 100/100 | 85.26 ms | 99.47 ms |
| quiet-stressed | 100/100 | 100/100 | 3469.44 ms | 83.56 ms |

Under pressure, legitimate dispatch-lateness p95 was 3172.37 ms before and 1.61 ms after. Individual-attempt p95 was 210.40 ms before and 82.50 ms after. These are separate distributions: their percentiles must not be added. The per-intent timing records show 48/100 legitimate intents beginning more than one second after their offered arrival in the first diagnostic. For example, its slowest intent took 3851.97 ms in total, with 3326.95 ms already spent before dispatch and approximately 525.04 ms processing afterward. Queue lateness remains part of every acceptance result; it is never subtracted from the gate.

The before sampler observed room/slot lock waits during pressure; the after sampler observed none. A 100 ms sampler can miss shorter waits and does not establish their complete duration. Separate actual-PostgreSQL regressions reproduce the concrete implementation issue: a paused booking used an exclusive room-row lock and blocked another slot. Shared room-row protection plus an exclusive slot-row lock lets the second slot complete, while same-slot competitors and updates of the room's enabled state still wait. A disabled room still rejects a later hold with no partial reservation or redemption.

Only `application-0.1.0-plain.jar` differs among the **100 child-classpath JAR hashes**. All **11 diagnostic parent-class hashes** match. Inventories were captured after each diagnostic completed, before its distribution was replaced; they are byte inventories, not an attestation of execution or host integrity. Exact input snapshots also differ in the associated regression tests and interface documentation. Both runs had zero observer errors. No raw JFR recordings, JVM environments, credentials, session state, permits or process logs are exported.

The selected pair supports a concrete contention correction and demonstrates client queue amplification in that observation. It cannot uniquely reconstruct the causes of every historical slow request; notably, its ordinary benign p95 did not improve. Shared-host timing and the diagnostic overhead remain qualifications. The [cause investigation](../../research/2026-11-19-pqc-performance-correction.md) relates these observations to the immutable failed collections and the final full comparison.

Inspect the original typed [before](before.json) and [after](after.json) observations, the [before artifact inventory](before-artifacts.json), [after artifact inventory](after-artifacts.json), and [byte inventory](sha256sums.txt).
