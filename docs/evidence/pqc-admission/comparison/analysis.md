# Repeated local observations

Each cell gives median [min–max] and available observations out of three planned seeds. Availability is metric-specific: a completed benign workload remains visible even if a later setup failed. Original failed/error arm records and gates remain unchanged.

| Arm | Benign FPR | Benign p95 ms | Quiet/control | Logical slot-minutes | Valid-actor peak holds | Free-intent FPR after occupied targets |
| --- | --- | --- | --- | --- | --- | --- |
| V1_BASELINE | 0.00% [0.00–0.00] (3/3) | 233.95 [192.18–477.92] (3/3) | 100.00% [100.00–100.00] (3/3) | 18.00 [18.00–18.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ED25519_BUDGET_OFF | 0.00% [0.00–0.00] (3/3) | 189.98 [123.13–296.39] (3/3) | 100.00% [98.00–100.00] (3/3) | 18.00 [18.00–19.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ED25519_BUDGET_ON | 0.00% [0.00–0.00] (3/3) | 355.38 [129.32–508.26] (3/3) | 100.00% [63.00–100.00] (3/3) | 4.00 [4.00–4.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 100.00% [100.00–100.00] (3/3) |
| ML_DSA_65_BUDGET_OFF | 0.00% [0.00–0.00] (3/3) | 295.38 [132.34–1539.34] (3/3) | 92.00% [69.00–99.00] (3/3) | 18.00 [18.00–18.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ML_DSA_65_BUDGET_ON | 0.00% [0.00–0.00] (3/3) | 150.06 [128.21–240.94] (3/3) | 100.00% [100.00–100.00] (3/3) | 4.00 [4.00–4.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 100.00% [100.00–100.00] (3/3) |

Original gate outcomes: FAIL=4, PASS=50.

The shared native host and fixed common load-generator queue are part of these end-to-end observations. A missed deadline is an observed usability failure; it does not by itself identify server-only crypto/DB capacity or establish that the signature algorithm caused it.

The approval budget and the post-quantum signature serve different purposes. Reduced single-actor occupancy is a policy effect. The many-account and competing-slot observations deliberately preserve residual abuse and legitimate-user cost. Logical occupancy is not elapsed physical throughput.

Paired ML-DSA-budget-on occupancy reduction versus the historical baseline:
- Seed 2026111901: 77.78%
- Seed 2026111902: 77.78%
- Seed 2026111903: 77.78%
