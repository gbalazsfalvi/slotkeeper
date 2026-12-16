# How much work follows a commit?

A hold can commit quickly while the downstream backlog grows. The two charts answer different questions and use different generations of the transport.

![Median of three batch p95 handoff times. Each batch contains 250 outbox rows. Lower is faster.](figures/latency.svg)

The initial v2 path wrote individual receipts. The later path groups primary writes by partition and changes claim and poll limits. The median fell from 1,607.55 to 509.31 ms. V1 needs one receipt while v2 waits for both. The baseline moved as well. These local timings include much more than serialisation.

![Older v1 burst study. Throughput is batch size divided by drain time. Higher is faster.](figures/scale.svg)

The million-row burst drained in 3,528.776 seconds. The final reconciliation covered 1,110,160 documents including seeds and earlier bursts. A separate paced study added 18,000 events over about an hour. Its historical receipt checks counts and drain. Do not transfer those throughput observations to v2.

---

[contract perf.py](../../scripts/contract_perf.py) · [Receipts](../../docs/booking-events/README.md) · [Scaling-study](../../docs/distributed/README.md)
