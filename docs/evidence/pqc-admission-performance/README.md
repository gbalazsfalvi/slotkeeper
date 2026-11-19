# Signed-admission performance correction evidence

These are original typed exports from fresh local execution, with the original frozen workload and thresholds. Earlier failures remain unchanged. The final comparison is a complete three-seed, five-arm collection, not selected diagnostic runs or a time-separated recovery assembly.

| Evidence | Outcome | Inspect |
| --- | --- | --- |
| Fresh security rehearsal | PASS | [HTML](security/report.html), [JSON](security/report.json), [provenance](security/provenance.json) |
| Complete frozen comparison | PASS, 54/54 gates | [HTML](comparison/report.html), [JSON](comparison/report.json), [all repetitions/ranges](comparison/analysis.md) |
| Actual desktop/mobile journeys | PASS | [JSON](browser/report.json) |
| Earlier full verification attempt 1 | ERROR | [JSON](earlier-validation-1/report.json), [HTML](earlier-validation-1/report.html) |
| Earlier full verification attempt 2 | ERROR | [JSON](earlier-validation-2/report.json), [HTML](earlier-validation-2/report.html) |
| Earlier full verification attempt 3 | PASS | [JSON](earlier-validation-3/report.json), [HTML](earlier-validation-3/report.html) |
| Earlier full verification attempt 4 | PASS | [JSON](earlier-validation-4/report.json), [HTML](earlier-validation-4/report.html) |
| Earlier complete correction comparison | FAIL | [JSON](earlier-comparison-1/report.json), [HTML](earlier-comparison-1/report.html) |
| Earlier signed browser verification | PASS | [JSON](earlier-browser-1/report.json) |

Execution-input SHA-256: `aa7085adeab6d06a2b164375e414446511a6b91f992f28ceb02ea8bc70cd2db0`. Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. Current security, browser and comparison manifests agree. Every completed workload records its actual server/response acknowledgements. The fixed historical binary remains an external exact-byte prerequisite for reproduction.

The additional [verified-check observations](verification-observations.json) derive 221 Java results from 41 freshly written JUnit XML files and eight browser cases from actual Playwright console summaries. Counts, module totals, completion times and private-report hashes are included; raw XML output, logs, traces and session data remain private. Both browser projects used zero configured retries.

The [cause investigation](../../research/2026-11-19-pqc-performance-correction.md) distinguishes product clock connection reuse, untimed test-owner pooling, unnecessary room serialization, and client/host scheduling. [Clock diagnostic method and limitations](../pqc-clock-reuse-diagnostic/README.md) explain the original preserved-binary pair; its unmodified [before](diagnostic/before.json) and [after](diagnostic/after.json) exports are included. The separate [dispatch diagnostic method](../pqc-dispatch-diagnostic/README.md) describes the instrumented [before](dispatch-diagnostic/before.json) and [after](dispatch-diagnostic/after.json) timings and [artifact inventory](dispatch-diagnostic/after-artifacts.json). Both pairs are diagnostic only and never substitute for the 15 complete acceptance arms. Raw JFR recordings remain private.

The [original five failures](../pqc-admission-fenced/README.md), their initial prerequisite error and the qualified earlier collection remain separate, immutable records. Current observations do not rewrite earlier failures. The original failed full-verification attempts included here are explicitly ERROR; they are not successful security gates. Intermediate passing verifications retain their own source identities and are distinct from the final verified source.

Private keys, credentials, complete permits, session state, process logs and runtime folders are excluded. Original exporter inventories cover their copied bytes. [Snapshot inventory](snapshot-sha256sums.txt), [portable ZIP](pqc-admission-performance-evidence.zip) and [ZIP SHA-256](download.sha256) support inspection. Hashes do not attest to host integrity or authorship. This is a bounded local reference, not certification, post-quantum TLS or a production capacity claim.
