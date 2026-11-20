# Selected timed-client database-state and JFR diagnostic

The [complete comparison](../pqc-timed-driver-complete-performance/README.md) remains **48 PASS / 6 FAIL**. This separate, single preselected ML-DSA-65/budget-on seed 2026111902 probe does **not** recover an arm, replace a gate or establish acceptance. No further unchanged complete benchmark was run.

## Exact execution and observations

The probe loaded the original installed `LoadDriver`, `BrowserActor`, `TimedHoldDriver` and `MeasurementFixture` from measurement JAR `a74ab40367ea795d55b8bef4c185953bc3d811593346c576e34db2514a700fa1`. It rejected any old instrumented driver overlay. All 100 actual child-classpath JAR hashes are retained in [observations](observations.json), and the execution input is `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`. The original workloads, offered deadlines, retries, cryptographic profile and V2 worker/pending limits remain unchanged. The fresh fixture, PostgreSQL state observer and four JFR recordings belong exclusively to this diagnostic process and its three directly owned children; no unrelated process/container was modified.

| Physical workload | Eligible successes by deadline | End-to-end p95 ms | Database samples | Observer errors | Observed blocked-state rows |
| --- | --- | --- | --- | --- | --- |
| benign | 200/200 | 2442.3975 | 219 | 0 | 0 |
| quiet-control | 100/100 | 103.1858 | 186 | 0 | 0 |
| quiet-stressed | 100/100 | 1237.7906 | 160 | 0 | 0 |

Every eligible diagnostic intent completed before its original deadline, but benign p95 remained 2442.3975 ms and quiet-stressed p95 1237.7906 ms. This does not reproduce the complete comparison's exact deadline-failure count and does not erase its failures. There is no fresh classical reference in this selected probe, so no new paired ML-DSA-overhead gate is computed from it.

## Database and process evidence

The original comparison separately recorded an actual Spring Session save failure: `CannotCreateTransactionException` caused by `SQLTransientConnectionException` while `JdbcIndexedSessionRepository$JdbcSession.save` acquired a connection. The pool reported twelve total/twelve active/zero idle/twenty-two waiting and an observed 3015 ms acquisition timeout against its unchanged configured 3000 ms. [Allowlisted recorded facts](recorded-pool-timeout.json). This locates one actual failure in session persistence; it is not a per-request trace proving the cause of every old timeout.

In the later diagnostic, 100 ms sampling found no rows with nonempty `pg_blocking_pids` during the three sampled windows. Many observed application sessions were `idle in transaction` with `ClientRead`, including SESSION, TRANSACTION_SETUP and other operation classes. PostgreSQL describes these as an open transaction without a currently executing query, and a server awaiting client input respectively. [PostgreSQL 18 monitoring reference](https://www.postgresql.org/docs/18/monitoring-stats.html). Operation labels classify the last statement when idle; they do not establish that statement is still running. Short waits, discrepancies between state columns and unsampled periods remain outside this observer's visibility. Zero observed blocked rows is not proof that no lock wait ever occurred.

The [numeric/method-only JFR summary](jfr-windows.json) records socket waits in JDBC/session/booking paths, receiver waits for the issuer, and physical-client waits. Concurrent-thread wait totals overlap and can exceed wall time; they are neither additive p95s nor a reconstructed critical path. Phase windows include untimed fixture preparation and observer/profiler overhead. Driver machine-CPU samples were:

| Window | Samples | Mean sampled machine CPU | Maximum sampled machine CPU |
| --- | --- | --- | --- |
| benign | 17 | 89.41% | 100.00% |
| quiet-control | 15 | 84.03% | 97.65% |
| quiet-stressed | 14 | 87.77% | 100.00% |

These observations show substantial shared-host activity in this selected run, not equal CPU across the earlier acceptance arms, reserved capacity or unique historical causation. The opaque relay's long socket-read totals also include legitimate time waiting for peer data; they are not evidence that the relay alone caused a stall. A previous [fixed TCP control](../pqc-timed-driver-prerequisite-diagnostic/README.md) did not support a source/flag change, and none was made.

## Reproducer and limits

[Actual probe source](TimedDriverWaitProbe.java.txt) and [allowlisted JFR reader](JfrWindowSummary.java.txt) are preserved. Compile only the probe into a fresh private class directory against `measurement/build/install/measurement/lib/*`; never use the old diagnostic directory containing replacement driver classes. Its argument is the explicit repository root. It validates the installed JAR/source identity and local Docker, runs exactly this selected case and writes a fresh private UUID directory. The observer samples roles/states/wait classes rather than SQL values, identities, tokens or payloads. Raw JFR, attach output, sessions, keys and process logs stay private.

The remaining work is to establish and reproduce a specific bottleneck before another product change, then verify that change under the unchanged acceptance contract. This diagnostic supports further investigation of request/session/SQL round trips and host scheduling; it does not justify declaring a unique cause, changing a timeout, raising a resource ceiling, tuning an unsupported TCP hypothesis or repeating unchanged acceptance until green. Canonical main adoption remains unperformed. [File inventory](sha256sums.txt).
