# Complete post-review repetition after host suspension

Recorded before the replacement collection on 20 November 2026.

The previous full collection, `20261119T164046Z-cdbddd1b`, is preserved as an **ERROR**: thirteen executions completed, two executions failed their prerequisites, and the gates are 46 PASS and 8 INCOMPLETE. Its exact input is `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`, with no source drift. An incomplete gate is not a passed gate.

The private launcher log started the third-seed ML-DSA-65 budget-off PostgreSQL container at 17:02:29 UTC. The Windows System log records Kernel-Power event 42 at 17:02:30.9366951 UTC, followed by the next-day Power-Troubleshooter event 1 at 07:34:08.8911495 UTC. The database readiness prerequisite timed out across that interruption. The remaining Ed25519 budget-on prerequisite also failed. These observations establish a host-suspension interruption; they do not identify the person or policy that initiated it or explain the five original performance failures.

Before this repetition, all 262 measured input files still match that collection's manifest, and the frozen workload SHA-256 remains `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`. Docker Desktop responds through its local named pipe.

Repeat **all fifteen** seeded arm executions as one new collection. Keep the old ERROR, every completed observation and all earlier failures. Do not recover selected arms, combine results across collections, change the source, alter thresholds, change arrivals/retries/deadlines/resources or tune the machine's power/performance configuration. No other owned heavy task runs concurrently. The unchanged post-review Java and browser verification remains associated with the same exact input; this repetition does not replace those observations.

The new collection must independently satisfy every original gate before delivery. If it is interrupted or fails, retain that result and investigate it as observed.
