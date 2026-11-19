# Local signed-admission evidence

The original JSON, Markdown and HTML exports below are unmodified bytes from actual local runs. The analysis files derive explicit observation counts and medians/ranges from those exports. This is not generated mockup data, certification or an end-to-end post-quantum TLS claim. The original v0.1.0 evidence remains separate and unchanged.

| Evidence | Observed outcome | Inspect |
| --- | --- | --- |
| Security rehearsal | PASS | [HTML](security/report.html), [JSON](security/report.json), [Markdown](security/report.md) |
| Frozen comparison | FAIL | [HTML](comparison/report.html), [JSON](comparison/report.json), [Markdown](comparison/report.md) |
| Earlier collection pilot | FAIL | [HTML](pilot-before-connection-reuse/report.html), [JSON](pilot-before-connection-reuse/report.json) |
| Desktop/mobile browser journeys | PASS | [JSON](browser/report.json) |
| Original fenced attempt | FAIL | [HTML](initial-fenced-attempt/report.html), [JSON](initial-fenced-attempt/report.json) |

Security execution-input SHA-256: `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`. Its provenance file identifies the fresh test execution and source revision. The 100-actor SQL race counts verified admissions and reports early rejections and safe SQL timeouts separately.

Comparison execution-input SHA-256: `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`. Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. The JSON retains every available arm, terminal sample, stage counter, gate and explicit missing/error outcome. [Median/range analysis](comparison/analysis.md) keeps the availability count explicit for each metric. A failed gate is not relabeled as a pass.

The earlier pilot retains all original observations, including two setup errors and its failed gates. Its source identity predates the bounded fixture-owner connection reuse repair. The corrected dataset has all 15 arm/seed observations under the same frozen plan, using the explicitly declared recovery below. No observation from the earlier pilot is substituted into it. Browser fixtures are independent of the measurement dataset and of persistent local booking history.

The repository also retains the [pre-fence collection](../pqc-admission/README.md) and its [review qualification](../../PQC_REVIEW.md). Its original numerical outcomes are not retroactively repaired or substituted into this collector. The current source records explicit server-work or historical-response acknowledgements; incomplete boundaries cannot become PASS. Earlier archives remain in the repository rather than being duplicated in this ZIP.

This completed comparison is explicitly assembled from fourteen completed original arms and one separately recorded, time-separated prerequisite-only recovery. The initial 15-arm attempt, its empty bootstrap ERROR, the recovery plan, the supplemental arm and its provenance are included unchanged. The original source and frozen workload agree; no performance outcome was retried. Read the [preregistered recovery rule](../../reproduction/2026-11-19-prerequisite-recovery.md) and [orchestration source](../../reproduction/PrerequisiteRecovery.java). It is not one uninterrupted collection.

The comparison distinguishes physical offered-arrival deadlines from owner-advanced logical decision time. Shared-host variability and the fixed load-generator queue are part of its end-to-end observations. It does not establish isolated server capacity. See [the method](../../PQC_MEASUREMENTS.md) and [delivery notes](../../DELIVERY.md).

Private keys, credentials, complete permits, session state, raw process output and runtime-folder dumps are excluded. Original inventories cover the copied exporter bytes. `snapshot-sha256sums.txt` covers this unpacked snapshot; `download.sha256` covers the separate ZIP download.

[Portable ZIP](pqc-admission-evidence.zip) · [ZIP SHA-256](download.sha256) · [Unpacked snapshot inventory](snapshot-sha256sums.txt)
