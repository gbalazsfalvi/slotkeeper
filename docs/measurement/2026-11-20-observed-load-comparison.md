# One complete comparison with an observed, shared-host start

Declared before starting another acceptance collection, following the owner's repeated instruction to proceed. The owner explicitly prohibited implementer intervention in another project's container. That prohibition remains in force; no external container operation is included.

## Correction to the preparation plan

The implementer added a strict quiet-start requirement after an interrupted collection and a failed repetition. Multiple bounded read-only observations did not meet that requirement. Those original `NOT_READY` observations remain unchanged. They are not failed product tests, and they are not relabeled `READY`.

The extra preparation rule is now replaced by an explicit **observed shared-host start**, recorded before the collection. This is a preparation-plan correction, not relaxation of any acceptance threshold. It gives up a quiet-start assertion and does not establish equivalent host load across sequential arms, isolated algorithm costs, or production capacity. The start observation describes a point in time, not guaranteed capacity throughout the run.

## Unchanged experiment

Run at most **one additional complete collection**, all fifteen executions (three frozen seeds and five arms). No additional collection has started since the complete 45 PASS / 9 FAIL result. Retain that result, the overnight ERROR, the pre-review 54/54 collection, the first correction's 52/2 outcome and the original five failures.

Keep exact measured input `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`, all 262 input files and frozen workload SHA-256 `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. The original SHA-pinned historical executable remains a prerequisite. Seeds, offered requests and arrival spacing, sixteen workers, queue size 512, eight warmup hold/cancel pairs, five-second offered deadlines, two-second attempts, seeded retries, approval policy, cryptographic profiles, completion fences and all resource ceilings remain unchanged.

Every original gate remains binding: zero queried invariant violations; benign false-positive rate strictly below 1%; quiet-workspace success at least 95% of its own control; at least 50% logical occupancy reduction; and paired ML-DSA p95 overhead at most 150 ms. No FAIL, ERROR or INCOMPLETE may become PASS through selection, subtraction of queue lateness, relaxed limits or a changed reference.

Record the complete outcome even if it fails. Do not repeat until green. A new failure requires investigation rather than another unmodified performance attempt. Canonical main adoption requires all 54 original gates to pass in that complete collection, followed by the independent normal-build, signed-flow, source-qualification and preservation checks. No other owned heavy task runs concurrently. All work remains local; no GitHub, release, website, power-policy, affinity or unrelated-workload change is authorized.
