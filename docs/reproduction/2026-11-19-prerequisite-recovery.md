# Prerequisite-only recovery rule

This rule is recorded before any supplemental measurement. It concerns the owned PostgreSQL initialization failure for `ED25519_BUDGET_OFF`, seed `2026111903`, in collection `20261119T124742Z-636a80ba`.

The original arm has `execution=ERROR`, `failure=PREREQUISITE`, no physical workloads and no logical result. PostgreSQL logged readiness, while its startup acknowledgement timed out and the container exited. That is a setup observation; no timed workload for that arm had started. The original error, logs, run record and eventual complete collection report remain preserved.

Exactly one supplemental attempt may recover an arm only when all of the following hold:

1. Its original outcome is ERROR/PREREQUISITE, with an empty physical map and null logical result.
2. The current execution-input hash still equals `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`; the original frozen plan is unchanged.
3. The seed, algorithm, budget, fresh-fixture topology, resources, warmup, request schedules, deadlines and gates remain unchanged.
4. The supplemental attempt executes the same `MeasurementFixture`, `LoadDriver` and `LogicalStudies` implementations from the measured distribution. Its orchestration source and artifact inventory receive separate hashes.
5. Every supplemental outcome is retained. A performance FAIL, workload error, incomplete server acknowledgement or nonempty original attempt is ineligible for this recovery. No retry is chosen using a measured performance result.

If the attempt completes, an explicitly assembled comparison may contain the 14 completed original arms plus this supplemental arm. The unmodified original collection, its prerequisite error, the supplemental provenance and actual execution order stay alongside it. The assembly is not described as one uninterrupted run. Time separation and the shared host remain limitations; three seeds do not establish population confidence or production capacity.

No operating-system/Docker clock, timeout, machine setting, product policy or gate is changed. This differs from the earlier mid-workload connection-reuse repair, which required repeating the entire experiment after its measurement code changed.
