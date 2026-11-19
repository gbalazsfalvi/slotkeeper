# Repeated local observations

Each cell gives median [min–max] and available observations out of three planned seeds. Availability is metric-specific: a completed benign workload remains visible even if a later setup failed. Original failed/error arm records and gates remain unchanged.

| Arm | Benign FPR | Benign p95 ms | Quiet/control | Logical slot-minutes | Valid-actor peak holds | Free-intent FPR after occupied targets |
| --- | --- | --- | --- | --- | --- | --- |
| V1_BASELINE | 0.00% [0.00–0.00] (3/3) | 83.33 [65.78–550.58] (3/3) | 100.00% [100.00–100.00] (2/3) | 18.00 [18.00–18.00] (2/3) | 200.00 [200.00–200.00] (2/3) | 0.00% [0.00–0.00] (2/3) |
| ED25519_BUDGET_OFF | 0.00% [0.00–0.00] (3/3) | 142.89 [117.86–149.67] (3/3) | 99.00% [87.00–100.00] (3/3) | 18.00 [18.00–18.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ED25519_BUDGET_ON | 0.00% [0.00–0.00] (3/3) | 212.99 [117.15–346.51] (3/3) | 83.00% [64.84–92.00] (3/3) | 4.00 [4.00–4.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 100.00% [100.00–100.00] (3/3) |
| ML_DSA_65_BUDGET_OFF | 0.00% [0.00–0.00] (3/3) | 372.11 [164.10–384.59] (3/3) | 95.00% [89.00–98.00] (3/3) | 18.00 [18.00–18.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ML_DSA_65_BUDGET_ON | 0.00% [0.00–0.00] (3/3) | 120.18 [115.30–297.88] (3/3) | 87.50% [75.00–100.00] (2/3) | 4.00 [4.00–4.00] (2/3) | 200.00 [200.00–200.00] (2/3) | 100.00% [100.00–100.00] (2/3) |

Original gate outcomes: FAIL=8, INCOMPLETE=9, PASS=37.

The shared native host and fixed common load-generator queue are part of these end-to-end observations. A missed deadline is an observed usability failure; it does not by itself identify server-only crypto/DB capacity or establish that the signature algorithm caused it.

The approval budget and the post-quantum signature serve different purposes. Reduced single-actor occupancy is a policy effect. The many-account and competing-slot observations deliberately preserve residual abuse and legitimate-user cost. Logical occupancy is not elapsed physical throughput.

Paired ML-DSA-budget-on occupancy reduction versus the historical baseline:
- Seed 2026111901: unobserved
- Seed 2026111902: 77.78%
- Seed 2026111903: unobserved
