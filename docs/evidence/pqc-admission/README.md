# Local signed-admission evidence

These are unmodified typed exports from actual local runs. They are not generated mockups, certification or an end-to-end post-quantum TLS claim. The original v0.1.0 evidence remains separate and unchanged.

| Evidence | Observed outcome | Inspect |
| --- | --- | --- |
| Security rehearsal | PASS | [HTML](security/report.html), [JSON](security/report.json), [Markdown](security/report.md) |
| Frozen comparison | FAIL | [HTML](comparison/report.html), [JSON](comparison/report.json), [Markdown](comparison/report.md) |
| Earlier collection pilot | FAIL | [HTML](pilot-before-connection-reuse/report.html), [JSON](pilot-before-connection-reuse/report.json) |
| Desktop/mobile browser journeys | PASS | [JSON](browser/report.json) |

Security execution-input SHA-256: `4d64462bd3db7110408c46b36ba7e06bceb6e8f44eaba17c6a90b26e2ec1ae4c`. Its provenance file identifies the fresh test execution and source revision. The 100-actor SQL race counts verified admissions and reports early rejections and safe SQL timeouts separately.

Comparison execution-input SHA-256: `4d64462bd3db7110408c46b36ba7e06bceb6e8f44eaba17c6a90b26e2ec1ae4c`. Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. The JSON retains every available arm, terminal sample, stage counter, gate and explicit missing/error outcome. [Median/range analysis](comparison/analysis.md) keeps the availability count explicit for each metric. A failed gate is not relabeled as a pass.

The earlier pilot retains all original observations, including two setup errors and its failed gates. Its source identity predates the bounded fixture-owner connection reuse repair. The final comparison repeats all 15 arms with the same frozen plan; it does not selectively substitute missing pilot observations. Browser fixtures are independent of the measurement dataset and of persistent local booking history.

The comparison distinguishes physical offered-arrival deadlines from owner-advanced logical decision time. Shared-host variability and the fixed load-generator queue are part of its end-to-end observations. It does not establish isolated server capacity. See [the method](../../PQC_MEASUREMENTS.md) and [delivery notes](../../DELIVERY.md).

Private keys, credentials, complete permits, session state, raw process output and runtime-folder dumps are excluded. Original inventories cover the copied exporter bytes. `snapshot-sha256sums.txt` covers this unpacked snapshot; `download.sha256` covers the separate ZIP download.
