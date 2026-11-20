# Timed-client prerequisite and negative transport diagnostic

The preceding [collection](../pqc-timed-driver-performance/README.md) remains **49 PASS / 1 FAIL / 4 INCOMPLETE**, with fourteen completed executions and one bootstrap ERROR. The valid seed 2026111902 ML-DSA-65/budget-on paired p95 difference remains **293.9637 ms against the original 150 ms limit**. Its ML-DSA benign p95 was 409.4686 ms and the classical reference 115.5049 ms. No later collection can erase that failure.

## Actual missing prerequisite

Seed 2026111903 ML-DSA-65/budget-off failed during `FixtureDatabase` construction, before application startup or an offered request. The allowlisted [exception diagnostic](bootstrap-diagnostic.json) records BOOTSTRAP and the actual exception-type chain. The private container log shows successful initdb, temporary PostgreSQL readiness, followed by `pg_ctl: server did not start in time` and an entrypoint exit with code 1. The Testcontainers log wait consequently failed. This establishes a database-bootstrap prerequisite error; it does not establish an OOM, full disk, host clock step, or a product-request failure. Raw container logs, generated URLs and credentials remain private.

Exactly two fresh owned checks then used the unchanged installed `FixtureDatabase`, its original PostgreSQL 18.7 image, two-CPU/512-MiB ceiling, migrations and seed setup. Both completed actual `SELECT 1` and server-version queries and closed their own resources: [all numeric observations](fresh-database-observations.json), [actual private-probe source](FreshDatabasePrerequisiteProbe.java.txt). Neither check retries a failure; neither is a latency acceptance gate or a guarantee of future host capacity. They are prerequisites for the one [complete replacement declaration](../../measurement/2026-11-20-timed-driver-complete-repetition.md).

## Rejected TCP hypothesis

A fixed ABAB control used the unchanged installed `EncryptedByteMeter` binary, one owned loopback peer, and three fixed chunk patterns. Only the two relay sockets in that diagnostic process toggled TCP_NODELAY false/true/false/true. Every block retained four warmups and all sixteen measured samples, with exact byte/content validation. The [JDK socket contract](https://docs.oracle.com/en/java/javase/21/docs/api/java.base/java/net/Socket.html#setTcpNoDelay(boolean)) defines the option; its mere availability is not evidence that it improves this workload.

| Pattern | Block | TCP_NODELAY | Actual p50 ms | Actual p95 ms |
| --- | --- | --- | --- | --- |
| 0 | 1 | false | 5.6407 | 6.9602 |
| 0 | 2 | true | 5.3196 | 7.8314 |
| 0 | 3 | false | 4.7319 | 6.0166 |
| 0 | 4 | true | 5.1366 | 7.6251 |
| 1 | 1 | false | 7.7298 | 10.5224 |
| 1 | 2 | true | 8.3217 | 10.4043 |
| 1 | 3 | false | 8.3055 | 11.1758 |
| 1 | 4 | true | 8.5042 | 9.6715 |
| 2 | 1 | false | 5.6212 | 6.4952 |
| 2 | 2 | true | 5.2470 | 7.0983 |
| 2 | 3 | false | 4.5415 | 7.0732 |
| 2 | 4 | true | 5.7782 | 9.0462 |

The toggled values did **not** produce a consistent improvement. No TCP flag, relay source, TLS profile or benchmark setting was changed. This is an opaque plaintext diagnostic, not a TLS/product/capacity result or a unique explanation of a historical latency tail. [All samples](relay-observations.json), [actual probe source](RelayCoalescingProbe.java.txt), [source/JAR identity and scope](diagnostic-metadata.json).

## Interpretation and retention

The measured execution input remains `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290` (265 files); frozen workload remains `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. The full replacement is bounded to one collection because the previous fifteen-execution protocol contains an actual prerequisite ERROR. It is not selected arm recovery, a threshold change, or permission to repeat an unchanged implementation until green. If that complete replacement fails, retain it and stop unchanged repetitions. No quiet-host, equal-load, stability, isolated-cryptography or production-capacity claim follows from these checks. No unrelated container was modified.
