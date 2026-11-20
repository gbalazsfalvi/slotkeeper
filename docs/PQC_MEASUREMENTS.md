# PQC admission measurements

This document describes the committed experiment and how to read its observations. The [frozen plan](measurement/pqc-v0.2-plan.json) was committed as `57dffd7` before comparison evaluation. Its exact SHA-256 is `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. A changed plan requires a separately versioned experiment; the CLI refuses different bytes.

## Treatments and resources

The historical v1 executable is a two-receiver baseline. The four signed arms have the same two-receiver/one-issuer topology and vary only Ed25519 versus ML-DSA-65 and approval budget off versus on. All original identity, CSRF, request, raw rate, booking, allowance and SQL controls stay enabled. Alternative algorithms/budgets cannot be activated in either normal product artifact.

Each native child has a 256 MiB maximum heap and `ActiveProcessorCount=2`. That setting is a JVM sizing hint, not a physical CPU quota. The PostgreSQL fixture has an actual two-CPU/512 MiB Docker quota and IPv4 loopback publication. Native JVMs share the contended Windows host. The runner uses 16 intent workers and a fixed 512-position harness queue; queue lateness counts against the offered deadline. Product admission itself has no waiting queue.

Untimed fixture-owner SQL uses a reusable pool of at most two connections. This avoids a new local TCP connection for every seed/reset query. It does not change either receiver's or the issuer's product pool, approval policy or measured arrivals. An actual PostgreSQL regression checks backend reuse rather than mocking it.

Three seeds, `2026111901`, `2026111902` and `2026111903`, determine arm order, benign intent order and retry jitter. Every seed remains visible. Medians and min/max over three repetitions describe these runs; they do not establish population confidence or production capacity.

## Physical workloads

One hundred synthetic authenticated actors each offer two different, uncontended future holds. The 200 benign intents arrive 75 ms apart. A second study offers 100 legitimate Studio North intents at 150 ms spacing, first alone and then with 300 Harbor requests at 20 ms spacing. These use separate fresh datasets. Identity/CSRF setup and eight uniform hold/cancel warmup cycles are outside timing.

Every intent keeps a five-second deadline from its scheduled arrival, including scheduler/queue lateness. An individual HTTP attempt is bounded by two seconds and the remaining deadline. Only transport failures, 429 and 503 are retried with the same intent/key and seeded 40–100 ms backoff. A Retry-After beyond the remaining deadline ends the intent. Failed or late eligible results count as false positives. Genuine slot conflicts are excluded; benign and quiet legitimate slots are declared uncontended.

p50/p95/p99 use nearest-rank percentiles over all eligible terminal results, including unsuccessful ones. Successful-only p95 is separately exported. Latency starts at offered arrival, not at the last successful retry.

## Calling-thread and transport observations

A fixed telemetry SPI surrounds ledger accounting, signing, the complete issuer call, verification and transactional booking. The normal implementation is a no-op. The measurement collector records calling-thread CPU nanoseconds, allocated bytes, elapsed time, calls and failures. Async JSSE/server work on other threads is excluded. Whole-process CPU deltas are exported separately through ProcessHandle. Unsupported observations are null, never a fabricated zero. The historical executable has no stage instrumentation.

An opaque bounded loopback TCP bridge counts the actual TLS stream bytes observed in each direction between receivers and issuer. TLS remains end to end, including normal chain/hostname checks and exact leaf pins. The meter does not decrypt or export payloads. It includes TLS framing and handshakes that occur in the measured interval, and excludes TCP/IP headers and retransmissions. Warmup/health traffic is outside that interval.

Compact JWS counts/encoded lengths, browser request entity bytes offered to HttpClient, received browser response entity bytes and encrypted internal stream bytes are different fields. Failed offered browser bodies are not asserted to have reached the wire. Maximum JWS length is cumulative since process start; workload counts/byte sums are deltas.

## Logical decision-time studies

The owner advances only a drained disposable dataset. Logical seconds and slot-minutes are not elapsed physical time or throughput. Each study has independent business/admission/session state; trusted fixture reset is not a product capability.

- **Expiry and reacquisition:** one actor, ten 60-second rounds, two fresh-key attempts per round, the original 120-second hold TTL and two-live-hold allowance. Integrate actual stored unconfirmed intervals, clipped to a 600-decision-second horizon.
- **Cancellation:** six sequential fresh hold/cancel cycles. Approval charges are not refunded.
- **Competing slots:** another actor holds a target; the legitimate actor makes three distinct occupied-slot attempts and then one free-slot attempt. Known occupied targets have their own observations. A denial on the final genuinely free intent remains a false positive, exposing the policy's usability cost.
- **Many valid actors:** 100 authorized actors each offer two holds on different slots. Report successful attempts, sampled peak active holds and active holds at the end. Per-actor limits do not identify a distributed population.

The live database clock's monotonicity trigger stays enforced. Discarding a fully drained fixture dataset recreates its singleton clock row; it does not issue a backward update against a live clock, weaken a committed migration or affect persistent local history.

## Server-completion boundaries

The corrected collector freezes both receivers' synchronous mutation handlers, then the independent issuer, and requires zero active handlers from each before a final snapshot, invariant query, dataset reset or owner clock advance. The acknowledgement is bounded; a missing, failed or timed-out acknowledgement makes the execution INCOMPLETE. Client deadlines remain unchanged, and waiting for server completion cannot turn a late client outcome into a successful intent.

Each resumed boundary receives a fresh fixture epoch. The private browser load client tags submitted requests; a receiver's outbound issuer call retains its originating request's epoch. Late queued or detached deliveries from an earlier epoch are rejected before business processing, including after the next dataset resumes. This instrumentation is present only in the measurement artifact. Normal product binaries have no epoch gate, filesystem control plane or additional browser authority field. The actual UI tests attach the fixture header through Playwright configuration, including their second browser context.

The historical SHA-pinned executable has synchronous booking handlers, no external issuer, and disabled maintenance workers in this fixture. A fully consumed response acknowledges its business operation. Any exchange without a complete acknowledgement poisons the historical fixture, even if a subsequent retry succeeds. Its owned processes are stopped, its dataset is not reused, and the result is INCOMPLETE. No completion or final-state counter is invented for that case.

Calling-thread stage counters are sampled after accepted service work drains. Whole-process CPU includes the fixture's observation/filter overhead. Encrypted-byte values remain observations of their declared interval; traffic after the final cutoff is not retroactively assigned to that interval. These distinctions preserve the difference between observed client outcomes, completed server effects and transport activity.

The original frozen workload already required drained boundaries. The correction implements that requirement without changing request counts, warmup, offered arrival schedules, seeds, resources, intent deadlines, algorithms, approval policies, exclusions or gates. The new source identity and per-workload boundary metadata distinguish the corrected collection from the original pre-fence evidence.

## Gates fixed before evaluation

| Gate | Requirement |
| --- | --- |
| Observed unauthorized/duplicate effects | Zero independently queried relational/allowance/redemption invariant violations |
| Benign false positives | Strictly below 1% |
| Quiet workspace headroom | At least 95% of its own unstressed successful-intent count |
| Single-actor expiry occupancy | At least 50% lower than the historical baseline |
| Algorithm overhead | ML-DSA benign p95 at most 150 ms above same-topology Ed25519, for each budget setting |

Every seed is evaluated. Failed gates remain FAIL; missing prerequisites or interrupted observations remain ERROR/INCOMPLETE. Business gate failures differ from a broken measurement fixture. The security rehearsal separately exercises forged authority, expiry, replay, outage and trust replacement; a zero invariant count in a benign workload is not a universal attack-resistance claim.

## Performance correction — current frozen-workload result

The **scoped mutation** change combines the membership check and fixed-minute rate-limit update into one PostgreSQL statement. The native test measured one connection checkout per authorized mutation admission after the change, down from two. The denied request created no bucket. The first full verification exposed a clock test fixture error. An atomic fixture update fixed it, and all 19 clock cases passed. [First verification attempt](evidence/pqc-scoped-mutation-verification-attempt/README.md).

The current source passed **233 Java tests, 18 React tests, 15 security categories and eight browser cases**. The full original benchmark recorded **54 PASS** across 15 scheduled combinations, of which 15 completed. Of the six gates that previously failed, 6 passed this time. 0 previously passing gates now have a nonpassing outcome. One source-specific run met every frozen gate. A separate local runtime exercise confirmed signed cross-receiver replay and history preservation. The reported timing belongs to the measured checkout. [Current evidence](evidence/pqc-scoped-mutation-performance/README.md).

Absolute eligible completions in observed cohorts were benign: 3000/3000, quiet-control: 1500/1500, quiet-stressed: 1500/1500. Gate identities and thresholds matched the preceding comparison. Shared-host timing varied across sequential observations. The native checkout count shows the direct change in database work. The benchmark reports the resulting end-to-end behavior under its observed conditions. [Current breakdown](evidence/pqc-scoped-mutation-performance/comparison-summary.json).

The largest positive paired ML-DSA-65 benign terminal p95 difference was 30.5940 ms against the frozen 150 ms limit. Actual driver peaks were 16 workers and 400 pending continuations across 45 physical cohorts. All queried physical invariants held. [Local runtime adoption](evidence/pqc-performance-local-adoption/README.md).

### Previous complete measurement

The preceding [complete comparison](evidence/pqc-timed-driver-complete-performance/README.md) was **48 PASS / 6 FAIL**, with **15 PASS** across fifteen scheduled combinations, no source drift and input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`. Fresh same-input verification passed 232 Java results/43 new XML files, 18 React tests, 15 security categories and eight actual browser cases with retries disabled. Functional success does not replace failed performance acceptance.

| Seed | Arm | Gate | Actual | Original limit | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | 11.00% | 1.00% | FAIL |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 55.00% | 95.00% | FAIL |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 3931.7849 ms | 150.0000 ms | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 93.00% | 95.00% | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | 23.00% | 1.00% | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 4260.9991 ms | 150.0000 ms | FAIL |

| Arm | Benign success per seed | Benign p95 ms: median [min–max] | Quiet control per seed | Quiet under pressure per seed | Observed seeds |
| --- | --- | --- | --- | --- | --- |
| Historical v1 | 200–200 / 200 | 257.24 [90.69–335.36] | 100–100 / 100 | 100–100 / 100 | 3/3 |
| Ed25519 / budget off | 200–200 / 200 | 111.92 [109.17–118.41] | 100–100 / 100 | 100–100 / 100 | 3/3 |
| Ed25519 / budget on | 200–200 / 200 | 1075.45 [107.21–1209.09] | 100–100 / 100 | 98–100 / 100 | 3/3 |
| ML-DSA-65 / budget off | 200–200 / 200 | 175.34 [116.04–215.35] | 100–100 / 100 | 93–100 / 100 | 3/3 |
| ML-DSA-65 / budget on | 154–200 / 200 | 5007.24 [85.41–5470.09] | 95–100 / 100 | 55–100 / 100 | 3/3 |

Observed benign successes total 2932/3000 across 15/15 available cohorts; quiet-control successes total 1495/1500, and quiet-stressed successes total 1446/1500. Missing observations are not zero or PASS. Actual physical datasets report 0 queried invariant violations and worker/pending peaks 16/400, within the original 16/512 bounds.

The frozen headroom calculation is stressed successes divided by control successes, against the original 0.95 minimum. The ML-DSA/budget-on third-seed control completed 95/100 while its stressed cohort completed 100/100; the resulting 100/95 ratio passes that relative gate despite five missing control deadlines. All absolute denominators remain explicit. This is a limitation of the relative metric, not evidence of better performance under attack or permission to change a threshold after observation.

The client is BOUNDED_READY_ATTEMPTS_V2. Scheduling arrival/retry waits within the same sixteen platform workers corrects the separately demonstrated [retry-sleep starvation mechanism](evidence/pqc-load-driver-diagnostic/README.md). This is a disclosed client execution-model change, not an unchanged-driver causal pair. The [review/fix record](PQC_TIMED_DRIVER_REVIEW.md) and [specification](superpowers/specs/2026-11-20-bounded-load-scheduling.md) retain the actual regressions and logical-peak correction. Full offered-to-completion latency still includes queue residence; all original offered schedules, seeds, keys, eight warmup pairs, 5000 ms deadlines, 2000 ms attempts, seeded 40–100 ms/Retry-After behavior, profiles, child/database ceilings, acknowledgement/epoch fences and all 54 gate calculations/thresholds remain binding.

The unchanged benign false-positive gate requires a rate strictly below 1%; headroom requires at least 95%; the paired ML-DSA benign terminal-p95 allowance is at most 150 ms. Both the range table and latency gate use `p95Millis`, including all terminal outcomes. The gate subtracts the matching Ed25519 value from the ML-DSA value. The separately exported `successfulP95Millis` is descriptive and is not substituted into acceptance.

The first collection at this same input retained [49 PASS / 1 FAIL / 4 INCOMPLETE](evidence/pqc-timed-driver-performance/README.md), including a valid 293.9637 ms paired-latency FAIL. A PostgreSQL fixture failed before application startup. After exactly two successful fresh owned database checks, the [single complete replacement](measurement/2026-11-20-timed-driver-complete-repetition.md) ran all fifteen combinations without any source or setting change. Preserve both counterexamples; no further unchanged acceptance repetition is authorized. The [separate wait diagnostic](evidence/pqc-timed-driver-wait-diagnostic/README.md) is not a replacement measurement or an independent causal proof.

The start point records shared-host load without quiet/equal-load or reserved-capacity guarantees. Stage means and separate percentile distributions cannot be added or assigned as the unique cause of each old request. The earlier original 49/5, 52/2, pre-review 54/54, overnight ERROR, E976 45/9 and 49/5, and source371 51/3 retain their original identities in the [evidence index](evidence/README.md). Canonical main adoption remains blocked by actual current-source performance acceptance; no normal-runtime/source/preservation proof is claimed for this correction.

## Original fenced collection — historical local observations

**Historical collection:** this section records the original fenced implementation and its five failures; the current complete correction is above.

The [final snapshot](evidence/pqc-admission-fenced/README.md) uses verified code `5674da5`, execution-input SHA-256 `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`, and the unchanged frozen plan. The fresh security run passed 207 Java results, 18 React tests and all 15 categories; independent signed browser fixtures passed all eight journeys. The 100-admitted-actor, two-JVM race observed one reservation/redemption/receipt/event, 99 slot conflicts, zero database timeouts and zero queried invariant violations. Its 64 early rejections are separate from the 100 counted admissions.

The corrected primary attempt completed 14 arms and retained one empty ERROR/PREREQUISITE: PostgreSQL logged readiness, but its startup acknowledgement timed out before any workload for Ed25519/budget-off seed `2026111903`. The [recovery rule](reproduction/2026-11-19-prerequisite-recovery.md) was committed before exactly one supplemental attempt. That arm used the same source, plan, measured implementations and resource/workload settings. Its public [orchestration source](reproduction/PrerequisiteRecovery.java), loaded class, distribution artifacts and original report are separately hashed in [provenance](evidence/pqc-admission-fenced/comparison/recovery-provenance.json).

The resulting dataset is an explicit assembly of fourteen unchanged original arms and one time-separated supplemental arm, not one uninterrupted collection. The original attempt, prerequisite ERROR and all supplemental results remain in the snapshot. No performance FAIL was retried, no missing metric was invented, and no gate was tuned. The primary attempt has 47 PASS / 3 FAIL / 4 INCOMPLETE gates; the completed assembly has **49 PASS / 5 FAIL**, with 15 completed executions and no source drift. Time separation adds host/order variability to the shared-host limitation.

All 3,000 benign intents completed by their offered deadlines, with no eligible conflict excluded. The 15-arm physical study offered 10,500 intents across its cohorts; retries are additional HTTP attempts. Every table row has three observations. p95 cells give median [min–max]; quiet cells give successful intents out of 100 under cross-workspace stress.

| Arm | Benign p95 ms | Quiet successes | Logical expiry slot-minutes |
| --- | --- | --- | --- |
| Historical v1 | 101.39 [65.86–104.44] | 100 [100–100] | 18 [18–20] |
| Ed25519, budget off | 115.95 [109.88–159.11] | 100 [94–100] | 18 [18–20] |
| Ed25519, budget on | 119.70 [112.03–135.23] | 100 [100–100] | 4 [4–4] |
| ML-DSA-65, budget off | 117.22 [103.13–605.27] | 100 [98–100] | 18 [18–18] |
| ML-DSA-65, budget on | 209.74 [127.50–1061.10] | 93 [50–100] | 4 [4–4] |

The five failed gates remain:

| Seed | Treatment | Gate | Observed | Frozen threshold |
| --- | --- | --- | --- | --- |
| 2026111902 | ML-DSA, budget on | Quiet headroom | 93% | At least 95% |
| 2026111903 | Ed25519, budget off, supplemental | Quiet headroom | 94% | At least 95% |
| 2026111903 | ML-DSA, budget on | Quiet headroom | 50% | At least 95% |
| 2026111903 | ML-DSA, budget off | Paired benign p95 overhead | 495.39 ms | At most 150 ms |
| 2026111903 | ML-DSA, budget on | Paired benign p95 overhead | 941.41 ms | At most 150 ms |

In this historical collection, the default ML-DSA/budget-on path **did not meet every performance gate**. The overhead figures are paired end-to-end observations, not isolated cryptographic costs. The reports retain terminal outcomes, all eligible latency samples, calling-thread stage observations, process CPU and encrypted-stream counters. Three local repetitions cannot establish population confidence or a production SLA.

The policy reduced single-actor expiry occupancy by 80%, 77.78% and 77.78% against the paired baseline. That is a decision-time policy effect, not a claim that post-quantum cryptography prevents bots. Every arm still reached 200 holds with 100 valid actors. Every budget-on repetition denied the free intent after three occupied-target approvals: a 100% false-positive rate for that deliberately difficult logical case. Cancellation and conflict charges expose the policy's legitimate-user cost.

[All repetitions, explicit availability and ranges](evidence/pqc-admission-fenced/comparison/analysis.md) sit beside the original typed exports. Server boundary metadata records two receiver acknowledgements and one issuer acknowledgement for each signed physical workload, or the two synchronous-response acknowledgements for the historical binary.

## Pre-fence collection — qualified after review

The values in this section are retained original observations. Final review found that client completion did not prove server completion before snapshots, resets and clock changes. Their complete server-state attribution and independent-dataset claims are not established. See [the review and correction](PQC_REVIEW.md). The source-identified collection above uses server acknowledgements; the original numerical gates remain unchanged below.

The [complete snapshot](evidence/pqc-admission/README.md) retains the security rehearsal, browser result, original collection pilot and final repeated comparison. The final comparison ran from `2026-11-19T11:26:15.165503500Z` to `2026-11-19T11:57:08.884496500Z`, at code revision `a5484f5`, with execution-input SHA-256 `4d64462bd3db7110408c46b36ba7e06bceb6e8f44eaba17c6a90b26e2ec1ae4c`. All 15 arm executions completed, source drift was false, and no prerequisite/collection error was reported. Its overall outcome is **FAIL: 50 passed gates and four failed gates**.

All 3,000 benign offered intents succeeded by deadline. All physical legitimate offered intents remained in the eligible denominator; no slot-conflict response was excluded from these uncontended cohorts. The full physical study offered 10,500 intents across all cohorts; retries are additional HTTP attempts.

Every row below has three observations. p95 cells give median [min–max] in milliseconds; quiet cells give successful legitimate intents out of 100 under cross-workspace stress. [The derived analysis](evidence/pqc-admission/comparison/analysis.md) keeps metric-specific availability explicit, with original JSON beside it.

| Arm | Benign p95 ms | Quiet successes | Logical expiry slot-minutes |
| --- | --- | --- | --- |
| Historical v1 | 233.95 [192.18–477.92] | 100–100 | 18–18 |
| Ed25519, budget off | 189.98 [123.13–296.39] | 98–100 | 18–19 |
| Ed25519, budget on | 355.38 [129.32–508.26] | 63–100 | 4–4 |
| ML-DSA-65, budget off | 295.38 [132.34–1539.34] | 69–99 | 18–18 |
| ML-DSA-65, budget on | 150.06 [128.21–240.94] | 100–100 | 4–4 |

The normal ML-DSA/budget-on treatment met every applicable gate in each seed, including its paired 150 ms overhead gate. Its single-actor logical occupancy fell from the paired historical 18 slot-minutes to four in every seed: 77.78%. That is the measured effect of the approval policy under this workload. The signature establishes permit authority; these observations do not establish population confidence or isolated algorithm/server capacity.

The four failures remain:

| Seed | Treatment | Gate | Observed | Frozen threshold |
| --- | --- | --- | --- | --- |
| 2026111902 | ML-DSA, budget off | Quiet headroom | 92% | At least 95% |
| 2026111903 | Ed25519, budget on | Quiet headroom | 63% | At least 95% |
| 2026111903 | ML-DSA, budget off | Quiet headroom | 69% | At least 95% |
| 2026111903 | ML-DSA, budget off | Paired benign p95 overhead | 1242.95 ms | At most 150 ms |

The failed quiet cohorts retain transport failures and safe 503 terminal outcomes. The fixed common load-generator queue, retries and offered-arrival lateness are included. These outcomes identify an end-to-end usability loss; they do not isolate its cause to cryptography or PostgreSQL. No threshold, seed or product limit was changed after observing it.

All arms retained a peak of 200 holds in the 100-valid-actor study. Every budget-on arm also denied the genuinely free intent after three known occupied-target attempts: a 100% false-positive rate for that deliberately difficult logical case. Both residual inventory abuse and legitimate-user cost remain part of the result. The security rehearsal separately reports 15 passing categories and zero observed duplicate effects in the admitted races.

## Reproduction and evidence boundaries

```powershell
./slotkeeper.ps1 pqc-rehearse
./slotkeeper.ps1 pqc-measure
./slotkeeper.ps1 pqc-browser
```

Use the corresponding Bash action on native Linux. Current Windows execution is observed; a native Linux run is not implied by syntax/shared-code checks.

Public exports contain typed synthetic outcomes, counters and hashes. Private keys, session state, complete permits, request bodies, credentials, raw process output and runtime folders are excluded. The original v0.1.0 tag and evidence are unchanged. Interrupted folders lacking a completed report are incomplete.

The first complete comparison at source `ebf5c38` retained all 15 arm records: 13 completed and two setup errors with SQLSTATE `08001`. Windows TCP endpoint-reuse events aligned with those failures; the owner fixture opened one connection per setup statement. That pilot remains evidence of the failed collection, including its failed availability gates. After a real-PostgreSQL regression reproduced 40 distinct backends for 40 owner queries, the fixture was repaired with the bounded pool above. The complete experiment is repeated, rather than replacing selected failed arms. The frozen plan, seeds, workloads, gates, deadlines, product limits and machine TCP settings are unchanged. A completed arm and a passed acceptance gate are separate concepts.

The exact historical baseline binary is deliberately outside Git at `.local/v1-baseline/application-v1-baseline.jar`, SHA-256 `78b286c6c4526fc0c5f2a576a39feb20fe5dd500052b3c2173dc3f9d959e9542`. Its pre-change production source was `f939a731820f276d107e58e3767bf7fcef8ea12a`; the baseline fixture correction changed tests only. Reproducing the identical five-arm dataset requires those exact binary bytes. A missing/different artifact is reported as ERROR, not silently replaced. The source and isolated four signed treatments remain inspectable independently; the repository does not distribute this 40 MiB historical binary.

The protocol uses ML-DSA-65 with the empty RFC 9964 context. The service channel is classical TLS 1.3. Signatures establish the authority of a permit; the measured abuse reduction, if observed, comes from the policy. Compromised receivers/signers/writers and many-account abuse remain explicit limits.
