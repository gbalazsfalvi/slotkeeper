# Post-review residual performance evidence

The complete 20 November collection is **FAIL: 45 PASS / 9 FAIL gates**. All fifteen executions completed; source drift is false. Functional verification and browser checks pass under the same input, but they do **not** close performance acceptance. No threshold, resource limit, schedule, retry, deadline or completion fence was relaxed.

| Evidence | Actual outcome | Inspect |
| --- | --- | --- |
| Complete comparison `20261120T074046Z-16bacb5f` | 45 PASS / 9 FAIL | [HTML](comparison/report.html), [JSON](comparison/report.json) |
| Overnight interrupted comparison | ERROR; 46 PASS / 8 INCOMPLETE | [HTML](interrupted-comparison/report.html), [JSON](interrupted-comparison/report.json) |
| Fresh strict verification | 223 Java results; 18 React tests; all seventy Gradle tasks executed | [Derived counts and hashes](verification-observations.json) |
| Security catalog | 15/15 PASS | [HTML](security/report.html), [JSON](security/report.json) |
| Actual desktop/mobile journeys | 8/8; retries disabled | [JSON](browser/report.json) |
| Selected waiting profile | DIAGNOSTIC ONLY; not acceptance | [Typed observations](diagnostic/observations.json), [numeric/method-only JFR summary](diagnostic/profile-summary.json) |
| Bounded host readiness | NOT_READY | [Point observations](host-readiness.json), [preregistered condition](../../measurement/2026-11-20-host-readiness-repetition.md) |

All current execution manifests have SHA-256 `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`. The frozen workload remains `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. Original [49/5](../pqc-admission-fenced/README.md), first correction [52/2 and pre-review 54/54](../pqc-admission-performance/README.md), and every exporter byte in this snapshot remain assigned to their actual code and run. The earlier pre-review passing comparison is not substituted for the new source's failed comparison.

## Observed failures

| Seed | Arm | Gate | Observed | Original threshold |
| --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 86.00% | 95.00% |
| 2026111901 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 88.00% | 95.00% |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 2496.14 ms | 150.00 ms |
| 2026111902 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | 35.00% | 1.00% |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 3099.94 ms | 150.00 ms |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 93.00% | 95.00% |
| 2026111903 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | 1.50% | 1.00% |
| 2026111903 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 58.00% | 95.00% |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 94.00% | 95.00% |

## Original five gates in this collection

These are matched by gate, seed and arm, with identical thresholds. A current PASS is an observation in this collection, not proof of an isolated historical cause or stability on another host. In particular, a negative paired latency difference can reflect a much slower Ed25519 reference measured at another time; it is not proof that ML-DSA itself is faster. Other seeds in this collection fail that same paired gate. The remaining FAILs keep acceptance open.

| Seed | Arm | Original failed gate | Original observation | Latest observation | Latest outcome | Unchanged threshold |
| --- | --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 93.00% | 100.00% | PASS | 95.00% |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 94.00% | 93.00% | FAIL | 95.00% |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 50.00% | 94.00% | FAIL | 95.00% |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 495.39 ms | -103.38 ms | PASS | 150.00 ms |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 941.41 ms | -4101.61 ms | PASS | 150.00 ms |

## Waiting profile and limits

The owner confirmed other intensive development tasks were running. Concurrent Docker point observations included 612.15% CPU outside this measurement session. The owned PostgreSQL fixture still had `NanoCpus=2000000000` and `Memory=536870912`. Docker CPU limits are ceilings, not reservations; see [the official resource documentation](https://docs.docker.com/engine/containers/resource_constraints/). No unrelated process/container or machine setting was changed.

One selected Ed25519/budget-on seed 2026111901 diagnostic used the same physical schedules, retries, deadlines, policy, bounded resources and original child distribution. Separate instrumented parent classes added numeric timing, 100 ms categorized database sampling and owned-process JFR. The [record](diagnostic/observations.json) includes hashes of all 100 child-classpath JARs. This observation has overhead and is not a randomized acceptance comparison.

All 100 quiet intents succeeded, but end-to-end p95 was 2959.2083 ms. Separate dispatch-lateness p95 was 2854.5003 ms and individual-attempt p95 was 179.4187 ms. Percentiles are different distributions and must not be added. Driver-observed machine CPU averaged 84.6013% over 15 phase samples and reached 100.0%; phase windows include untimed preparation. The largest sampled GC pause across all recorded phases was 22.0093 ms. The 100 ms pressure sampler observed no blocked room/slot lock; short waits may be missed. These observations show queue amplification during a heavily shared-host observation, not a unique cause for every historical failure or a proof of sufficient production capacity.

The [cause investigation](../../research/2026-11-19-pqc-performance-correction.md) distinguishes the independently reproduced connection/lifecycle/room-lock corrections from this residual result. The [readiness rule](../../measurement/2026-11-20-host-readiness-repetition.md) permits at most one further complete repetition after independently observed available host capacity. A failed or incomplete collection is not permission for repeat-until-green selection or canonical main integration.

Private keys, credentials, sessions, raw logs, JFR recordings, event payloads and runtime folders are excluded. The profile summary contains only numeric values and Java method names. [Inventory](snapshot-sha256sums.txt), [portable ZIP](pqc-admission-performance-residual.zip), and [ZIP hash](download.sha256) preserve public bytes; they do not attest to host integrity or authorship. This is local evidence only.
