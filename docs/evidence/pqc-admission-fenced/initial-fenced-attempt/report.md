# Slotkeeper signed-admission comparison

Outcome: **FAIL**

Source SHA-256: `895e6140c5dbe8866f915ed8be54830aad775d7e5c2080c10df00f180231776d`  
Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`

Native JVMs share a contended host; processor hints are not CPU quotas. PostgreSQL has an actual Docker quota. Three local repetitions do not establish production capacity.

## Physical arrivals

Latency includes bounded retries and lateness against offered arrival. Failed eligible intents keep their original five-second deadline. The legitimate slots are declared uncontended; genuine competing-slot attempts have a separate denominator.

| Seed | Arm | Execution | Success / eligible | FPR | p95 ms | p99 ms | Quiet / control | TLS stream bytes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 112.032 | 153.105 | 100 / 100 | 344750 |
| 2026111901 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 127.505 | 304.953 | 100 / 100 | 1213611 |
| 2026111901 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 65.859 | 74.023 | 100 / 100 | not applicable |
| 2026111901 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 159.115 | 195.585 | 100 / 100 | 344746 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 117.223 | 165.356 | 98 / 100 | 1210754 |
| 2026111902 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 115.954 | 137.012 | 100 / 100 | 344756 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 103.126 | 136.372 | 100 / 100 | 1210752 |
| 2026111902 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 104.442 | 184.555 | 100 / 100 | not applicable |
| 2026111902 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 209.745 | 420.605 | 93 / 100 | 1217448 |
| 2026111902 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 135.234 | 180.845 | 100 / 100 | 344752 |
| 2026111903 | ED25519_BUDGET_OFF | ERROR | unobserved | unobserved | unobserved | unobserved | unobserved | not applicable |
| 2026111903 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 101.386 | 128.404 | 100 / 100 | not applicable |
| 2026111903 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 1061.101 | 1536.851 | 50 / 100 | 1339534 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 605.268 | 912.597 | 100 / 100 | 1244758 |
| 2026111903 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 119.695 | 146.202 | 100 / 100 | 344750 |

## Logical decision time

The drained fixture clock advances across 600 decision seconds. These slot-minutes are not elapsed physical time or throughput. Three occupied-slot approvals may consume the legitimate actor's budget before one genuinely free request; that usability cost remains visible. Many valid actors can still accumulate inventory.

| Seed | Arm | Unconfirmed slot-minutes | Cancelled | Free-intent FPR after conflicts | Valid-actor peak holds |
| --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111901 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111901 | V1_BASELINE | 20.000 | 6 | 0.00% | 200 |
| 2026111901 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111902 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111902 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111903 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | ED25519_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |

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
| 2026111901 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 0.980 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.800 | 0.500 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | -41.892 | 150.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | 15.473 | 150.000 |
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
| 2026111902 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | FAIL | 0.930 | 0.950 |
| 2026111902 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | -12.828 | 150.000 |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | 74.511 | 150.000 |
| 2026111903 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | INCOMPLETE | unobserved | 0.000 |
| 2026111903 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | INCOMPLETE | unobserved | 0.010 |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | INCOMPLETE | unobserved | 0.950 |
| 2026111903 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | FAIL | 0.500 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | INCOMPLETE | unobserved | 150.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | FAIL | 941.406 | 150.000 |

Gate units: effects <= 0; benign FPR < 0.01; quiet success/control >= 0.95; occupancy reduction >= 0.50; ML-DSA minus same-topology Ed25519 p95 <= 150 ms. Every seed must meet its gate. Missing values remain unobserved.

CPU and allocation are aggregate calling-thread observations around ledger, signing, issuer call, verification and booking. Async threads are excluded. Whole-process CPU is separate in JSON; unsupported values are null. JWS length, browser entities and actual encrypted TLS stream bytes are separate fields. The bridge excludes TCP/IP headers and retransmissions. Maximum JWS length is cumulative since process start; per-workload count/byte totals are deltas.

All v1 controls stay active. Alternative algorithms/policies exist only in the isolated measurement artifact. Original evidence and tags are unchanged. This is not a security certification or end-to-end post-quantum TLS.
