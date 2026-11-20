# Bounded ready-attempt client: verified prerequisites

Final code `617f346`, execution input `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`, has 265 measured inputs. These are actual functional prerequisites for a separate complete performance collection; they do **not** establish performance acceptance.

| Check | Actual result | Inspect |
| --- | --- | --- |
| Old-loop scheduling regression | Six real-HTTP cases, one FAIL: an independently eligible quiet request loses its deadline behind retry-sleep workers | [Original RED/GREEN observations](scheduling-regressions.json) |
| Initial timed scheduling | Six new cases and all 31 measurement unit cases PASS; no deadline, retry value or worker/queue limit relaxed | [Original scoped observations](scheduling-regressions.json) |
| Review reporting regression | Seventeen nonretrying same-time offers: expected17/actual16 RED; offered-to-completion overlap fixes it | [Review RED/GREEN observations](logical-peak-review-regressions.json) |
| Final focused checks | Seven new cases and all 32 measurement unit cases PASS, plus Javadoc/Spotless | [Observations](logical-peak-review-regressions.json) |
| Fresh strict verification | 232 Java results, zero failures/errors/skips, 43 new XML reports, 18 React tests, all 70 Gradle tasks executed in 13m11s | [Derived counts and hashes](verification-observations.json), [provenance](security/provenance.json) |
| Security catalog | 15/15 PASS | [HTML](security/report.html), [JSON](security/report.json) |
| Actual desktop/mobile journeys | 8/8 PASS, retries disabled; desktop 16.8 s, mobile 11.9 s | [Original JSON](browser/report.json), [derived counts](verification-observations.json) |

The [specification](../../superpowers/specs/2026-11-20-bounded-load-scheduling.md), [one scoped review/fix pass](../../PQC_TIMED_DRIVER_REVIEW.md) and [preregistered new-model collection](../../measurement/2026-11-20-timed-driver-comparison.md) state the client-model change and attribution limits. Arrival and retry waits no longer park a worker; at most sixteen platform workers execute HTTP steps and at most512 accepted intents own pending continuations. Live logical concurrency includes waiting before first dispatch and is exported separately. All original offered schedules, keys, seeds, retries, deadlines, resource ceilings, completion fences and 54 gate calculations/thresholds remain binding.

The [controlled old-pattern diagnostic](../pqc-load-driver-diagnostic/README.md), [blocking-model51/3](../pqc-transaction-setup-performance/README.md), [one-statement SQL correction](../pqc-transaction-setup-correction/README.md) and every earlier outcome remain separate source-specific records. The fake HTTP control demonstrates client scheduling, not native product capacity or the unique cause of every old failed request.

Typed exporter bytes are copied unchanged. Raw XML, console/browser logs, keys, permits, credentials and runtime folders stay private. [Inventory](sha256sums.txt) provides byte integrity, not independent host attestation.
