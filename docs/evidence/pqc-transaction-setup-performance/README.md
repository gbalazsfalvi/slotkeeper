# Declared shared-host comparison

The complete collection `20261120T115629Z-7b20409b` is **FAIL**: {'PASS': 51, 'FAIL': 3}. Execution outcomes: {'PASS': 15} across fifteen arms. Source drift is false. This result is retained irrespective of acceptance; no failed arm is selectively recovered.

Inspect the original exporter [HTML](comparison/report.html), [JSON](comparison/report.json), [source manifest](comparison/source-manifest.json), [workload](comparison/workload-plan.json), [execution metadata in the original report](comparison/report.json) and [numeric start observation](start-observation.json). The [declaration](../../measurement/2026-11-20-transaction-setup-comparison.md) preceded the collection. All original 54 gates, workloads, retries, deadlines, cryptographic profiles and resource ceilings remain binding.

The start point recorded Windows CPU 41% and total container CPU 372.34 core-percent on 16 logical engine processors. It is one observation, not a quiet-host guarantee, equal-load experiment, isolated algorithm comparison or production-capacity proof. No unrelated container or machine configuration was changed. Earlier NOT_READY observations remain unchanged.

## Gates that did not pass

| Seed | Arm | Gate | Actual | Original threshold | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 72.00% | 95.00% | FAIL |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 188.2046 ms | 150.0000 ms | FAIL |
| 2026111903 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 55.00% | 95.00% | FAIL |

## Original five failures in this collection

Matching uses gate, arm and seed with identical thresholds. A paired latency difference can reflect a slow Ed25519 reference; it does not isolate cryptographic cost. A later result cannot rewrite an earlier result.

| Seed | Arm | Gate | Original actual | This collection | Outcome |
| --- | --- | --- | --- | --- | --- |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 93.00% | 100.00% | PASS |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | 94.00% | 100.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | 50.00% | 100.00% | PASS |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | 495.3866 ms | 113.5319 ms | PASS |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | 941.4056 ms | -318.2923 ms | PASS |

All executable inputs match `371f05d52ace29df9698c137b791789e8c6679441c933b5f1da1a383fdc0a460`. The earlier [225 Java / 18 React / 15 security / eight browser observations](../pqc-transaction-setup-correction/README.md) belong to that same measured input. The [original 49/5](../pqc-admission-fenced/README.md), [52/2 and pre-review 54/54](../pqc-admission-performance/README.md), [overnight ERROR and 45/9](../pqc-admission-performance-residual/README.md), and [readiness observations](../pqc-readiness-resumption/README.md) remain immutable. This collection does not supersede their actual identities.
