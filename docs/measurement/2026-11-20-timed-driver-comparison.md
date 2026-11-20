# One complete comparison with bounded ready-attempt scheduling

Declared before performance collection for execution input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290` (265 inputs), code revision `617f346`.

## Why the client model changes

The [blocking-driver 51 PASS / 3 FAIL collection](../evidence/pqc-transaction-setup-performance/README.md) remains immutable. A separate [real-HTTP control](../evidence/pqc-load-driver-diagnostic/README.md) observed sixteen actual retry-sleep stacks: an independently successful quiet request took 1901.5222 ms, but waited 3770.7345 ms for a worker under the blocking pattern and exhausted its five-second deadline. This demonstrates a client-side starvation mechanism, not the unique cause of every historical delay.

The physical client now uses `BOUNDED_READY_ATTEMPTS_V2`: arrival and retry waits are scheduled continuations in the same sixteen-platform-thread executor. At most 512 offers are admitted, and each owns at most one pending continuation. At most sixteen worker steps execute HTTP work concurrently. Logical intents may remain live while waiting; their reported peak uses the overlap from each original offered timestamp through recorded completion and includes first-dispatch queue waiting. Worker and pending peaks are separately exported and must stay within 16/512. This is a disclosed change of client execution model, not an unchanged-driver causal pair.

The [single scoped method/code review](../PQC_TIMED_DRIVER_REVIEW.md) accepted the resource/timing/retry/fence claims and found one Important logical-peak reporting defect. A real-HTTP seventeen-offer, nonretrying regression observed expected17/actual16, then passed after interval-overlap accounting. All seven new cases and all 32 measurement unit cases, Javadoc and formatting passed. Review does not establish performance acceptance or host integrity.

## Required fresh prerequisites

Before collection, require completed whole verification: 232 Java results from 43 newly written XML reports, zero failures/errors/skips, 18 React tests and 15 security categories. Require eight actual desktop/mobile browser cases with retries disabled. All execution manifests must match the exact input above. These prerequisites are not assumed by this declaration; capture actual completed observations before starting.

## Frozen values and complete retention

Run exactly one complete collection: all three original seeds and all five original arms. Frozen workload SHA-256 stays `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`; historical baseline executable stays `78b286c6c4526fc0c5f2a576a39feb20fe5dd500052b3c2173dc3f9d959e9542`.

Preserve all 54 gate calculations and thresholds, offered actor/intent/key schedules, seeded order and index/random mapping, profiles, approval policy, eight warmup pairs, 16 platform HTTP workers, 512 pending bound, 5000 ms offered deadlines, 2000 ms attempts, 150-attempt maximum, seeded 40–100 ms backoff and Retry-After decisions. Queue lateness and idle retry time still count from the original offered timestamp. No deadline resets, subtraction of queue delay, selected arm recovery, changed exclusion or missing-to-zero conversion is allowed. Complete-body acknowledgements, historical baseline poisoning, signed server/epoch fences, real invariant queries and child/database resource ceilings remain intact.

Record an actual numeric shared-host start point, without a quiet-host, equal-load, isolated-algorithm or production-capacity claim. Run no other owned heavy task concurrently. The owner prohibited intervention in unrelated containers; no external container or machine-policy operation is authorized. No raw identity, permit, secret, session or process log enters public evidence.

Preserve every FAIL, ERROR and INCOMPLETE, including the original 49/5, first correction 52/2, pre-review 54/54, overnight ERROR, E976 45/9 and 49/5, and one-statement source371 51/3. Do not repeat an unchanged implementation until green. Canonical local adoption requires current-source54/54 plus observed worker/pending bounds, then independent normal-build, signed two-receiver, actual-source and history/configuration/key-preservation proofs. No GitHub, release or portfolio publication is part of this collection.
