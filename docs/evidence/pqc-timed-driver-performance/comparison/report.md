# Slotkeeper signed-admission comparison

Outcome: **FAIL**

Source SHA-256: `a9c454448cea9a7bf1c05442005bdd5a8d2181ff2d77340daea1f845dbc9d290`  
Frozen workload SHA-256: `4502ed47d9a480609ffad4dde26b890439c6f57ed8183ef4a9403523a7faca4c`

Native JVMs share a contended host; processor hints are not CPU quotas. PostgreSQL has an actual Docker quota. Three local repetitions do not establish production capacity.

## Physical arrivals

Latency includes bounded retries and lateness against offered arrival. Failed eligible intents keep their original five-second deadline. The legitimate slots are declared uncontended; genuine competing-slot attempts have a separate denominator.

| Seed | Arm | Execution | Success / eligible | FPR | p95 ms | p99 ms | Quiet / control | TLS stream bytes |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 2026111901 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 100.290 | 112.543 | 100 / 100 | 344756 |
| 2026111901 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 88.082 | 106.931 | 100 / 100 | 1210752 |
| 2026111901 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 69.243 | 74.800 | 100 / 100 | not applicable |
| 2026111901 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 89.067 | 106.773 | 100 / 100 | 344754 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 89.213 | 119.227 | 100 / 100 | 1210748 |
| 2026111902 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 107.736 | 130.012 | 100 / 100 | 344748 |
| 2026111902 | ML_DSA_65_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 114.620 | 137.700 | 100 / 100 | 1210750 |
| 2026111902 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 75.787 | 90.737 | 100 / 100 | not applicable |
| 2026111902 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 409.469 | 524.505 | 100 / 100 | 1239850 |
| 2026111902 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 115.505 | 136.322 | 100 / 100 | 344752 |
| 2026111903 | ED25519_BUDGET_OFF | PASS | 200 / 200 | 0.00% | 96.800 | 128.113 | 100 / 100 | 344758 |
| 2026111903 | V1_BASELINE | PASS | 200 / 200 | 0.00% | 108.174 | 154.068 | 100 / 100 | not applicable |
| 2026111903 | ML_DSA_65_BUDGET_ON | PASS | 200 / 200 | 0.00% | 119.815 | 213.088 | 100 / 100 | 1210756 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ERROR | unobserved | unobserved | unobserved | unobserved | unobserved | not applicable |
| 2026111903 | ED25519_BUDGET_ON | PASS | 200 / 200 | 0.00% | 135.536 | 398.078 | 100 / 100 | 355427 |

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
| 2026111903 | ED25519_BUDGET_OFF | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | V1_BASELINE | 18.000 | 6 | 0.00% | 200 |
| 2026111903 | ML_DSA_65_BUDGET_ON | 4.000 | 3 | 100.00% | 200 |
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
| 2026111901 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111901 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111901 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111901 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | 0.146 | 150.000 |
| 2026111901 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | -12.208 | 150.000 |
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
| 2026111902 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | PASS | 6.883 | 150.000 |
| 2026111902 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | FAIL | 293.964 | 150.000 |
| 2026111903 | V1_BASELINE | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | V1_BASELINE | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | V1_BASELINE | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ED25519_BUDGET_OFF | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ED25519_BUDGET_OFF | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ED25519_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ED25519_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ED25519_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ED25519_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ATOMIC_EFFECTS | INCOMPLETE | unobserved | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | BENIGN_FALSE_POSITIVES | INCOMPLETE | unobserved | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | QUIET_WORKSPACE_HEADROOM | INCOMPLETE | unobserved | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ATOMIC_EFFECTS | PASS | 0.000 | 0.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | BENIGN_FALSE_POSITIVES | PASS | 0.000 | 0.010 |
| 2026111903 | ML_DSA_65_BUDGET_ON | QUIET_WORKSPACE_HEADROOM | PASS | 1.000 | 0.950 |
| 2026111903 | ML_DSA_65_BUDGET_ON | EXPIRY_OCCUPANCY_REDUCTION | PASS | 0.778 | 0.500 |
| 2026111903 | ML_DSA_65_BUDGET_OFF | ML_DSA_LATENCY_OVERHEAD | INCOMPLETE | unobserved | 150.000 |
| 2026111903 | ML_DSA_65_BUDGET_ON | ML_DSA_LATENCY_OVERHEAD | PASS | -15.721 | 150.000 |

Gate units: effects <= 0; benign FPR < 0.01; quiet success/control >= 0.95; occupancy reduction >= 0.50; ML-DSA minus same-topology Ed25519 p95 <= 150 ms. Every seed must meet its gate. Missing values remain unobserved.

CPU and allocation are aggregate calling-thread observations around ledger, signing, issuer call, verification and booking. Async threads are excluded. Whole-process CPU is separate in JSON; unsupported values are null. JWS length, browser entities and actual encrypted TLS stream bytes are separate fields. The bridge excludes TCP/IP headers and retransmissions. Maximum JWS length is cumulative since process start; per-workload count/byte totals are deltas.

All v1 controls stay active. Alternative algorithms/policies exist only in the isolated measurement artifact. Original evidence and tags are unchanged. This is not a security certification or end-to-end post-quantum TLS.
