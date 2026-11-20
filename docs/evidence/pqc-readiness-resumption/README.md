# Resumed readiness and checkout preflight

This snapshot records preparation, not a successful performance comparison or canonical adoption. **No additional acceptance collection started.** The latest complete comparison remains [45 PASS / 9 FAIL](../pqc-admission-performance-residual/README.md). Its source is `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`; no Java, build input, frozen workload, resource ceiling or acceptance threshold changed during this resumption.

| Observation | Actual outcome | Point samples | Final consecutive qualified samples | Inspect |
| --- | --- | --- | --- | --- |
| resumed | NOT_READY | 18 | 0 | [JSON](resumed-readiness.json) |
| drain | NOT_READY | 36 | 0 | [JSON](drain-readiness.json) |
| owner | NOT_READY | 18 | 0 | [JSON](owner-readiness.json) |

The [declared conditions and bounded extensions](../../measurement/2026-11-20-resumed-host-readiness.md) preceded any additional acceptance result: three consecutive samples at least thirty seconds apart, each Windows CPU <=50% and total running-container CPU <=100%. Every window ended without that sequence. CPU values are point observations, not synchronized full-run utilization or proof of a unique historical cause. The earlier [eighteen-point NOT_READY record](../pqc-admission-performance-residual/host-readiness.json) remains immutable.

The owner explicitly declined implementer intervention in another project's container and undertook arranging host capacity. No external pause, unpause, stop, configuration, affinity or power-policy operation occurred. [Execution state](execution.json) records zero external container operations and no measurement start; private resource identifiers and the proposed action remain excluded.

## Read-only checkout prediction

All **262 measured inputs** match the committed source after Git's declared normalization. A normal checkout is predicted to have **257 byte-identical inputs** and the same five previously recorded non-Java line-ending-only differences. [Preflight observations](checkout-preflight.json) contain the actual input map and paths. This is a prediction from committed blobs and attributes, not an observation of an updated canonical checkout or a transfer of native timing. Actual main fast-forward, normal build, signed two-receiver hold/replay/cancel and history/configuration/key preservation checks remain pending.

Canonical main remains at `76c7f4e`; its existing normal runtime and state were not replaced. The one additional complete fifteen-execution comparison may proceed only after actual available host capacity is observed, with every original gate unchanged. No prior passing source or selected diagnostic substitutes for that requirement. No GitHub, release or website action is included.

Private values, keys, credentials, runtime folders, session data, process names, raw logs and unrelated resource identities are excluded. [Inventory](sha256sums.txt) preserves these public bytes; it is not an independent audit or host-integrity attestation.
