# Declared shared-host comparison

The complete collection `20261120T133558Z-90596b52` is **FAIL**: {'PASS': 48, 'FAIL': 6}. Execution outcomes: {'PASS': 15} across fifteen arms. Source drift is false. This result is retained irrespective of acceptance; no failed arm is selectively recovered.

Inspect the original exporter [HTML](comparison/report.html), [JSON](comparison/report.json), [source manifest](comparison/source-manifest.json), [workload](comparison/workload-plan.json), [execution metadata in the original report](comparison/report.json) and [numeric start observation](start-observation.json). The [declaration](../../measurement/2026-11-20-timed-driver-complete-repetition.md) preceded the collection. All original 54 gates, workloads, retries, deadlines, cryptographic profiles and resource ceilings remain binding.

The start point recorded Windows CPU 59% and total container CPU 1066.74 core-percent on 16 logical engine processors. It is one observation, not a quiet-host guarantee, equal-load experiment, isolated algorithm comparison or production-capacity proof. No unrelated container or machine configuration was changed. Earlier NOT_READY observations remain unchanged.

## Gates that did not pass

| Seed | Arm | Gate | Actual | Original threshold | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | 11.00% | 1.00% | FAIL |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 55.00% | 95.00% | FAIL |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 3931.7849 ms | 150.0000 ms | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 93.00% | 95.00% | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | 23.00% | 1.00% | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 4260.9991 ms | 150.0000 ms | FAIL |

## Original five failures in this collection

Matching uses gate, arm and seed with identical thresholds. A paired latency difference can reflect a slow Ed25519 reference; it does not isolate cryptographic cost. A later result cannot rewrite an earlier result.

| Seed | Arm | Gate | Original actual | This collection | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 93.00% | 55.00% | FAIL |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 94.00% | 100.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 50.00% | 105.26% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 495.3866 ms | 56.9277 ms | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 941.4056 ms | 4260.9991 ms | FAIL |

The first collection at the **same execution input** remains [49 PASS / 1 valid latency FAIL / 4 INCOMPLETE](../pqc-timed-driver-performance/README.md), with fourteen completed executions and one PostgreSQL-bootstrap prerequisite ERROR. Exactly two [fresh owned database checks](../pqc-timed-driver-prerequisite-diagnostic/README.md) passed before the one complete replacement above. No source or setting changed between these two timed-model collections. The valid previous 293.9637 ms paired-latency FAIL remains unchanged. This complete replacement does not authorize another unchanged repetition until green; it supplies a complete protocol and preserves its actual outcome.

All executable inputs match `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`. The earlier [232 Java / 18 React / 15 security / eight browser observations](../pqc-timed-driver-correction/README.md) belong to that same measured input. The [original 49/5](../pqc-admission-fenced/README.md), [52/2 and pre-review 54/54](../pqc-admission-performance/README.md), [overnight ERROR and 45/9](../pqc-admission-performance-residual/README.md), and [readiness observations](../pqc-readiness-resumption/README.md) remain immutable. This collection does not supersede their actual identities.
