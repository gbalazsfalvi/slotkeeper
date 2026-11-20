# Declared shared-host comparison

The complete collection `20261120T130000Z-5d95bad7` is **FAIL**: {'PASS': 49, 'FAIL': 1, 'INCOMPLETE': 4}. Execution outcomes: {'PASS': 14, 'ERROR': 1} across fifteen arms. Source drift is false. This result is retained irrespective of acceptance; no failed arm is selectively recovered.

Inspect the original exporter [HTML](comparison/report.html), [JSON](comparison/report.json), [source manifest](comparison/source-manifest.json), [workload](comparison/workload-plan.json), [execution metadata in the original report](comparison/report.json) and [numeric start observation](start-observation.json). The [declaration](../../measurement/2026-11-20-timed-driver-comparison.md) preceded the collection. All original 54 gates, workloads, retries, deadlines, cryptographic profiles and resource ceilings remain binding.

The start point recorded Windows CPU 11% and total container CPU 1061.81 core-percent on 16 logical engine processors. It is one observation, not a quiet-host guarantee, equal-load experiment, isolated algorithm comparison or production-capacity proof. No unrelated container or machine configuration was changed. Earlier NOT_READY observations remain unchanged.

## Gates that did not pass

| Seed | Arm | Gate | Actual | Original threshold | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 293.9637 ms | 150.0000 ms | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | not observed | 0.00% | INCOMPLETE |
| 2026111903 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | not observed | 1.00% | INCOMPLETE |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | not observed | 95.00% | INCOMPLETE |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | not observed | 150.0000 ms | INCOMPLETE |

## Original five failures in this collection

Matching uses gate, arm and seed with identical thresholds. A paired latency difference can reflect a slow Ed25519 reference; it does not isolate cryptographic cost. A later result cannot rewrite an earlier result.

| Seed | Arm | Gate | Original actual | This collection | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 93.00% | 100.00% | PASS |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 94.00% | 100.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 50.00% | 100.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 495.3866 ms | not observed | INCOMPLETE |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 941.4056 ms | -15.7210 ms | PASS |

All executable inputs match `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`. The earlier [232 Java / 18 React / 15 security / eight browser observations](../pqc-timed-driver-correction/README.md) belong to that same measured input. The [original 49/5](../pqc-admission-fenced/README.md), [52/2 and pre-review 54/54](../pqc-admission-performance/README.md), [overnight ERROR and 45/9](../pqc-admission-performance-residual/README.md), and [readiness observations](../pqc-readiness-resumption/README.md) remain immutable. This collection does not supersede their actual identities.
