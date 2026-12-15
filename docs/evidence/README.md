# Evidence collections

| Collection | Status and interpretation |
| --- | --- |
| [Slot alerts](slot-alerts/README.md) | Local Kafka delivery, broker interruption, rebalancing, database rollback and restart observations. Includes two separate sets of client timings. |
| [Scoped mutation local main adoption](pqc-performance-local-adoption/README.md) | Normal launch, exact signed receipt replay across two receivers, cancellation, data and key preservation, and canonical source verification passed. |
| [Scoped mutation admission comparison](pqc-scoped-mutation-performance/README.md) | 54 PASS. One checkout instead of two for the scoped rate limiter. 233 Java and eight browser cases passed at this input. |
| [First scoped mutation verification](pqc-scoped-mutation-verification-attempt/README.md) | ERROR in the clock fixture before browser or benchmark execution. The rejected result is retained. |
| [Previous complete timed-client comparison](pqc-timed-driver-complete-performance/README.md) | 48 PASS / 6 FAIL; 15 PASS, all fifteen combinations retained, exact A9 input. Current performance acceptance and adoption remain open. |
| [Targeted database-state/JFR diagnostic](pqc-timed-driver-wait-diagnostic/README.md) | One selected current-driver case; instrumentation adds overhead and never replaces acceptance. Raw JFR/logs remain private. |
| [First same-input timed-client collection](pqc-timed-driver-performance/README.md) | 49 PASS / 1 valid latency FAIL / 4 INCOMPLETE; fourteen executions PASS, one PostgreSQL bootstrap ERROR before application traffic. |
| [Fresh prerequisites and negative TCP control](pqc-timed-driver-prerequisite-diagnostic/README.md) | Exactly two owned real database bootstraps PASS; fixed ABAB TCP control did not support a source change. |
| [Timed-client functional verification](pqc-timed-driver-correction/README.md) | 232 Java/43 new XML, 18 React, 15 security and eight actual browser cases PASS; scheduling and logical-peak RED/GREEN regressions. |
| [Controlled retry-sleep diagnostic](pqc-load-driver-diagnostic/README.md) | Independently eligible quiet request loses its deadline in the old blocking client pattern; diagnostic only. |
| [One-statement blocking-client comparison](pqc-transaction-setup-performance/README.md) | Complete 51 PASS / 3 FAIL at source371; all original five matching combinations passed but overall acceptance remained failed. |
| [Transaction setup regression](pqc-transaction-setup-correction/README.md) | Actual PostgreSQL 2-to-1 setup executions, limits/default restoration unchanged; 225 Java/18 React/15 security/eight browser PASS at source371. |
| [Declared observed-load E976 comparison](pqc-observed-load-comparison/README.md) | Complete 49/5 with unchanged E976 code and numeric shared-host start, without a quiet-host claim. |
| [Resumed readiness and checkout preflight](pqc-readiness-resumption/README.md) | Bounded owner-managed observations NOT_READY; no new acceptance run. All 262 committed inputs match after Git normalization; actual adoption was not observed in that historical snapshot. |
| [Post-review residual result](pqc-admission-performance-residual/README.md) | 223 Java/18 React/15 security/8 browser PASS; complete unchanged comparison45 PASS / 9 FAIL. Includes overnight ERROR, exact exports, selected waiting profile and bounded host-readiness observations; retained historical failure; current outcome above also remains failed. |
| [Pre-review performance correction](pqc-admission-performance/README.md) | 54/54 unchanged gates in one complete fifteen-arm collection; fresh 221 Java/18 React/15 security/8 browser checks. Original failures, earlier correction 52/2 and verification errors remain inspectable. |
| [Clock connection diagnostic](pqc-clock-reuse-diagnostic/README.md) | Selected preserved-binary before/after physical observations. Diagnostic only; original workload and all 100 loaded JAR hashes are explicit. |
| [Dispatch and room-lock diagnostic](pqc-dispatch-diagnostic/README.md) | Separate numeric dispatch/attempt timings and PostgreSQL wait samples. One sequential instrumented pair, not acceptance evidence; raw JFR remains private. |
| [Earlier canonical local main adoption](pqc-admission-local-adoption/README.md) | Normal launch, existing-history preservation, two-receiver signed hold/replay/cancel and role/key isolation PASS for the earlier fenced implementation. Exact checkout manifest and five line-ending-only differences are explicit; this is not a new timed comparison. |
| [Original signed-admission collection with completion fences](pqc-admission-fenced/README.md) | 15 security categories and eight browser journeys PASS. All 15 comparison observations are available; 49 gates PASS and five FAIL. Explicit assembly of fourteen completed original arms and one preregistered, time-separated prerequisite-only recovery; the original ERROR is preserved. |
| [Signed-admission collection before the completion-fence fix](pqc-admission/README.md) | Original client outcomes and numerical gates remain intact. Complete server-state attribution and independence of reused datasets were not established. Read the [review qualification](../PQC_REVIEW.md) before interpreting it. |
| [Original v0.1.0](v0.1.0/README.md) | Frozen historical product release and its original verification. |

The corrected collection has its own source identity, byte inventories and actual captures. A later collection never rewrites an earlier run's failed gates, missing observations or source identity. The [measurement method](../PQC_MEASUREMENTS.md) distinguishes physical offered-arrival deadlines, server completion and logical decision time.

[Curated README link corrections](README_LINK_CORRECTIONS.md) disclose four metadata-only fixes; original exporter bytes and every observed outcome remain unchanged.
