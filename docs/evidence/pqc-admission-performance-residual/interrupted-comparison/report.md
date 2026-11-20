# Slotkeeper signed-admission comparison

Outcome: **ERROR**

Source SHA-256: `e97688eec5885f1e3f1491e93ddbd7968b2b1cef0c5415b6601061f49f2853a2`  
Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`

Native JVMs share a contended host; processor hints are not CPU quotas. PostgreSQL has an actual Docker quota. Three local repetitions do not establish production capacity.

## Physical arrivals

Latency includes bounded retries and lateness against offered arrival. Failed eligible intents keep their original five-second deadline. The legitimate slots are declared uncontended; genuine competing-slot attempts have a separate denominator.

| Seed | Arm | Execution | Success / eligible | FPR | p95 ms | p99 ms | Quiet / control | TLS stream bytes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 79.931 | 94.991 | 100 / 100 | 344762 |
| 2026111901 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 77.305 | 92.134 | 100 / 100 | 1210756 |
| 2026111901 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 80.831 | 87.167 | 100 / 100 | not applicable |
| 2026111901 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 84.666 | 97.903 | 100 / 100 | 344754 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 126.377 | 201.995 | 100 / 100 | 1210752 |
| 2026111902 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 93.690 | 110.419 | 100 / 100 | 344754 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 101.672 | 170.881 | 100 / 100 | 1210758 |
| 2026111902 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 64.941 | 265.543 | 100 / 100 | not applicable |
| 2026111902 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 88.547 | 126.231 | 100 / 100 | 1210752 |
| 2026111902 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 96.024 | 115.715 | 100 / 100 | 344746 |
| 2026111903 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 92.319 | 114.093 | 100 / 100 | 344752 |
| 2026111903 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 60.103 | 65.209 | 100 / 100 | not applicable |
| 2026111903 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 73.325 | 89.418 | 100 / 100 | 1210758 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ERROR | unobserved | unobserved | unobserved | unobserved | unobserved | not applicable |
| 2026111903 | ED25519_BUDGET_ON | ERROR | unobserved | unobserved | unobserved | unobserved | unobserved | not applicable |

## Logical decision time

The drained fixture clock advances across 600 decision seconds. These slot-minutes are not elapsed physical time or throughput. Three occupied-slot approvals may consume the legitimate actor's budget before one genuinely free request; that usability cost remains visible. Many valid actors can still accumulate inventory.

| Seed | Arm | Unconfirmed slot-minutes | Cancelled | Free-intent FPR after conflicts | Valid-actor peak holds |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111901 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111901 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111901 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111902 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111903 | ED25519_BUDGET_OFF | 20.000 | 6 | 0.00% | 200 |
| 2026111903 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |

## Frozen gates

| Seed | Arm | Gate | Outcome | Observed | Threshold |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | 41.711 | 150.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | -2.627 | 150.000 |
| 2026111902 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111902 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | 7.982 | 150.000 |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | -7.478 | 150.000 |
| 2026111903 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | INCOMPLETE | unobserved | 0.000 |
| 2026111903 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | INCOMPLETE | unobserved | 0.010 |
| 2026111903 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | INCOMPLETE | unobserved | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | INCOMPLETE | unobserved | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | INCOMPLETE | unobserved | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | INCOMPLETE | unobserved | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | INCOMPLETE | unobserved | 150.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | INCOMPLETE | unobserved | 150.000 |

Gate units: effects <= 0; benign FPR < 0.01; quiet success/control >= 0.95; occupancy reduction >= 0.50; ML-DSA minus same-topology Ed25519 p95 <= 150 ms. Every seed must meet its gate. Missing values remain unobserved.

CPU and allocation are aggregate calling-thread observations around ledger, signing, issuer call, verification and booking. Async threads are excluded. Whole-process CPU is separate in JSON; unsupported values are null. JWS length, browser entities and actual encrypted TLS stream bytes are separate fields. The bridge excludes TCP/IP headers and retransmissions. Maximum JWS length is cumulative since process start; per-workload count/byte totals are deltas.

All v1 controls stay active. Alternative algorithms/policies exist only in the isolated measurement artifact. Original evidence and tags are unchanged. This is not a security certification or end-to-end post-quantum TLS.
