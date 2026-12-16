# The signature and the budget

Does a different signature change the amount of time a valid actor can occupy? The historical study varied both the algorithm and the grant budget. The two effects must be read separately.

![Median benign request p95 in milliseconds over three seeds. Selected arms of the frozen comparison.](figures/comparison.svg)

## Read the unfavourable result

In the ML-DSA-65 arm, the median logical slot-minutes fell from 18 with the budget off to 4 with it on. The occupied-target experiment also showed a cost. The median false-positive rate for a subsequent free intent rose from 0% to 100%. The budget can deny a legitimate attempt after earlier approvals.

The signed rehearsal passed its security checks. The frozen comparison failed. For seed 2026111902 the ML-DSA-65 budget-on arm reported quiet-workspace headroom of 0.930 against a 0.950 gate. That single miss suffices to reject an all-gates-pass claim.

> Inference limit · The budget-on ML-DSA-65 arm’s benign p95 ranged from 127.50 to 1,061.10 ms. Shared-host timing and the full request path contribute to these observations. The chart cannot isolate signature cost. The product exposes no algorithm switch.

---

[Fenced-run](../../docs/evidence/pqc-admission-fenced/README.md) · [Analysis](../../docs/evidence/pqc-admission-fenced/comparison/analysis.md) · [BenchmarkGates.java](../../measurement/src/main/java/io/github/gbalazsfalvi/slotkeeper/measurement/BenchmarkGates.java)
