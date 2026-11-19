# Slotkeeper signed-admission comparison

Outcome: **FAIL**

Source SHA-256: `7ce55a4d0e85e079b8d2edef65eb2232d32469e912ee407a62ebc10e29f62e06`  
Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`

Native JVMs share a contended host; processor hints are not CPU quotas. PostgreSQL has an actual Docker quota. Three local repetitions do not establish production capacity.

## Physical arrivals

Latency includes bounded retries and lateness against offered arrival. Failed eligible intents keep their original five-second deadline. The legitimate slots are declared uncontended; genuine competing-slot attempts have a separate denominator.

| Seed | Arm | Execution | Success / eligible | FPR | p95 ms | p99 ms | Quiet / control | TLS stream bytes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 212.988 | 288.799 | 83 / 100 | 342944 |
| 2026111901 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 297.881 | 389.015 | 100 / 100 | 1200407 |
| 2026111901 | V1_BASELINE | ERROR | 200 / 200 | 0.00% | 550.581 | 837.691 | unobserved | not applicable |
| 2026111901 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 142.893 | 230.533 | 99 / 100 | 331558 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 164.098 | 412.677 | 95 / 100 | 1197558 |
| 2026111902 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 117.858 | 233.043 | 100 / 100 | 335335 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 384.595 | 561.897 | 98 / 100 | 1210948 |
| 2026111902 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 83.333 | 86.831 | 100 / 100 | not applicable |
| 2026111902 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 120.179 | 143.000 | 75 / 100 | 1197558 |
| 2026111902 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 346.512 | 413.833 | 59 / 91 | 339163 |
| 2026111903 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 149.669 | 199.397 | 87 / 100 | 331560 |
| 2026111903 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 65.775 | 75.800 | 100 / 100 | not applicable |
| 2026111903 | ML_DSA_65_BUDGET_ON | ERROR | 200 / 200 | 0.00% | 115.299 | 202.027 | unobserved | 1197548 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 372.113 | 472.368 | 89 / 100 | 1200417 |
| 2026111903 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 117.155 | 129.960 | 92 / 100 | 331558 |

## Logical decision time

The drained fixture clock advances across 600 decision seconds. These slot-minutes are not elapsed physical time or throughput. Three occupied-slot approvals may consume the legitimate actor's budget before one genuinely free request; that usability cost remains visible. Many valid actors can still accumulate inventory.

| Seed | Arm | Unconfirmed slot-minutes | Cancelled | Free-intent FPR after conflicts | Valid-actor peak holds |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111901 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111901 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111902 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111903 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |

## Frozen gates

| Seed | Arm | Gate | Outcome | Observed | Threshold |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | V1_BASELINE | ATOMIC_EFFECTS | INCOMPLETE | unobserved | 0.000 |
| 2026111901 | V1_BASELINE | BENIGN_FALSE_POSITIVES | INCOMPLETE | unobserved | 0.010 |
| 2026111901 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | INCOMPLETE | unobserved | 0.950 |
| 2026111901 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 0.990 | 0.950 |
| 2026111901 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | FAIL | 0.830 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 0.950 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | INCOMPLETE | unobserved | 0.500 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | 21.205 | 150.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | 84.893 | 150.000 |
| 2026111902 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | FAIL | 0.648 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 0.980 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | FAIL | 0.750 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | FAIL | 266.737 | 150.000 |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | -226.333 | 150.000 |
| 2026111903 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | FAIL | 0.870 | 0.950 |
| 2026111903 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | FAIL | 0.920 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | FAIL | 0.890 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | INCOMPLETE | unobserved | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | INCOMPLETE | unobserved | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | INCOMPLETE | unobserved | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | INCOMPLETE | unobserved | 0.500 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | FAIL | 222.444 | 150.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | INCOMPLETE | unobserved | 150.000 |

Gate units: effects <= 0; benign FPR < 0.01; quiet success/control >= 0.95; occupancy reduction >= 0.50; ML-DSA minus same-topology Ed25519 p95 <= 150 ms. Every seed must meet its gate. Missing values remain unobserved.

CPU and allocation are aggregate calling-thread observations around ledger, signing, issuer call, verification and booking. Async threads are excluded. Whole-process CPU is separate in JSON; unsupported values are null. JWS length, browser entities and actual encrypted TLS stream bytes are separate fields. The bridge excludes TCP/IP headers and retransmissions. Maximum JWS length is cumulative since process start; per-workload count/byte totals are deltas.

All v1 controls stay active. Alternative algorithms/policies exist only in the isolated measurement artifact. Original evidence and tags are unchanged. This is not a security certification or end-to-end post-quantum TLS.
