# Repeated local observations

Each cell gives median [min–max] and available observations out of three planned seeds. Availability is metric-specific: a completed benign workload remains visible even if a later setup failed. Original failed/error arm records and gates remain unchanged.

| Arm | Benign FPR | Benign p95 ms | Quiet/control | Logical slot-minutes | Valid-actor peak holds | Free-intent FPR after occupied targets |
| --- | --- | --- | --- | --- | --- | --- |
| V1_BASELINE | 0.00% [0.00–0.00] (3/3) | 101.39 [65.86–104.44] (3/3) | 100.00% [100.00–100.00] (3/3) | 18.00 [18.00–20.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ED25519_BUDGET_OFF | 0.00% [0.00–0.00] (3/3) | 115.95 [109.88–159.11] (3/3) | 100.00% [94.00–100.00] (3/3) | 18.00 [18.00–20.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ED25519_BUDGET_ON | 0.00% [0.00–0.00] (3/3) | 119.70 [112.03–135.23] (3/3) | 100.00% [100.00–100.00] (3/3) | 4.00 [4.00–4.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 100.00% [100.00–100.00] (3/3) |
| ML_DSA_65_BUDGET_OFF | 0.00% [0.00–0.00] (3/3) | 117.22 [103.13–605.27] (3/3) | 100.00% [98.00–100.00] (3/3) | 18.00 [18.00–18.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 0.00% [0.00–0.00] (3/3) |
| ML_DSA_65_BUDGET_ON | 0.00% [0.00–0.00] (3/3) | 209.74 [127.50–1061.10] (3/3) | 93.00% [50.00–100.00] (3/3) | 4.00 [4.00–4.00] (3/3) | 200.00 [200.00–200.00] (3/3) | 100.00% [100.00–100.00] (3/3) |

Original gate outcomes: FAIL=5, PASS=49.

The shared native host and fixed common load-generator queue are part of these end-to-end observations. A missed deadline is an observed usability failure; it does not by itself identify server-only crypto/DB capacity or establish that the signature algorithm caused it.

The approval budget and the post-quantum signature serve different purposes. Reduced single-actor occupancy is a policy effect. The many-account and competing-slot observations deliberately preserve residual abuse and legitimate-user cost. Logical occupancy is not elapsed physical throughput.

Paired ML-DSA-budget-on occupancy reduction versus the historical baseline:
- Seed 2026111901: 80.00%
- Seed 2026111902: 77.78%
- Seed 2026111903: 77.78%
