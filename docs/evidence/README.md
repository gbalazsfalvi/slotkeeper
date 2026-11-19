# Evidence collections

| Collection | Status and interpretation |
| --- | --- |
| [Canonical local main adoption](pqc-admission-local-adoption/README.md) | Normal launch, existing-history preservation, two-receiver signed hold/replay/cancel and role/key isolation PASS. Exact checkout manifest and five line-ending-only differences are explicit; this is not a new timed comparison. |
| [Final signed-admission collection with completion fences](pqc-admission-fenced/README.md) | 15 security categories and eight browser journeys PASS. All 15 comparison observations are available; 49 gates PASS and five FAIL. Explicit assembly of fourteen completed original arms and one preregistered, time-separated prerequisite-only recovery; the original ERROR is preserved. |
| [Signed-admission collection before the completion-fence fix](pqc-admission/README.md) | Original client outcomes and numerical gates remain intact. Complete server-state attribution and independence of reused datasets were not established. Read the [review qualification](../PQC_REVIEW.md) before interpreting it. |
| [Original v0.1.0](v0.1.0/README.md) | Frozen historical product release and its original verification. |

The corrected collection has its own source identity, byte inventories and actual captures. A later collection never rewrites an earlier run's failed gates, missing observations or source identity. The [measurement method](../PQC_MEASUREMENTS.md) distinguishes physical offered-arrival deadlines, server completion and logical decision time.
