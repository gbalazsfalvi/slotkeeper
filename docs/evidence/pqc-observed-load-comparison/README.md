# Declared shared-host comparison

The complete collection `20261120T111126Z-b2261b00` is **FAIL**: {'PASS': 49, 'FAIL': 5}. Execution outcomes: {'PASS': 15} across fifteen arms. Source drift is false. This result is retained irrespective of acceptance; no failed arm is selectively recovered.

Inspect the original exporter [HTML](comparison/report.html), [JSON](comparison/report.json), [source manifest](comparison/source-manifest.json), [workload](comparison/workload-plan.json), [execution metadata in the original report](comparison/report.json) and [numeric start observation](start-observation.json). The [declaration](../../measurement/2026-11-20-observed-load-comparison.md) preceded the collection. All original 54 gates, workloads, retries, deadlines, cryptographic profiles and resource ceilings remain binding.

The start point recorded Windows CPU 82% and total container CPU 735.68 core-percent on 16 logical engine processors. It is one observation, not a quiet-host guarantee, equal-load experiment, isolated algorithm comparison or production-capacity proof. No unrelated container or machine configuration was changed. Earlier NOT_READY observations remain unchanged.

## Gates that did not pass

| Seed | Arm | Gate | Actual | Original threshold | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 94.00% | 95.00% | FAIL |
| 2026111901 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 87.00% | 95.00% | FAIL |
| 2026111901 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 88.00% | 95.00% | FAIL |
| 2026111901 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 409.9305 ms | 150.0000 ms | FAIL |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 564.0205 ms | 150.0000 ms | FAIL |

## Original five failures in this collection

Matching uses gate, arm and seed with identical thresholds. A paired latency difference can reflect a slow Ed25519 reference; it does not isolate cryptographic cost. A later result cannot rewrite an earlier result.

| Seed | Arm | Gate | Original actual | This collection | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 93.00% | 100.00% | PASS |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 94.00% | 99.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 50.00% | 100.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 495.3866 ms | -31.2784 ms | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 941.4056 ms | 564.0205 ms | FAIL |

All executable inputs match `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`. The earlier [223 Java / 18 React / 15 security / eight browser observations](../pqc-admission-performance-residual/README.md) belong to that same measured input. The [original 49/5](../pqc-admission-fenced/README.md), [52/2 and pre-review 54/54](../pqc-admission-performance/README.md), [overnight ERROR and 45/9](../pqc-admission-performance-residual/README.md), and [readiness observations](../pqc-readiness-resumption/README.md) remain immutable. This collection does not supersede their actual identities.
