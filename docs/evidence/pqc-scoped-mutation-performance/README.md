# Scoped mutation admission results

The mutation rate limiter now checks current membership and records an authorized attempt in a single PostgreSQL statement. The regression observed two connection checkouts before the change and one afterward. The same test verified that a foreign scope returned `NOT_FOUND` and created no counter. All 16 native HTTP security tests, application Javadoc and formatting passed. [Comparison declaration](../../measurement/2026-11-20-scoped-mutation-comparison.md).

The [first verification attempt](../pqc-scoped-mutation-verification-attempt/README.md) stopped on a clock fixture that computed an update below the stored decision time. The fixture now advances from the later of the stored time and the database wall clock in one SQL statement. A native test explicitly sets the stored time ahead of wall time and checks the required advance before completing the booking journey.

Fresh verification at execution input `7c879772ba9f7564c8e282fa00c579761cf82911185e32d54ac9edc5fb28be5c` passed 233 Java tests from 43 XML reports, all 15 security categories and eight actual browser journeys with zero retries. [Security export](security/report.html), [browser export](browser/report.json) and [observed counts](verification-observations.json).

The frozen performance collection is **54 PASS**. Execution outcomes are 15 PASS. Every gate threshold matches the preceding collection. [Original comparison](comparison/report.html), [numeric gate transitions](comparison-summary.json) and [shared-host start observation](start-observation.json).

| Workload | Previous successes / eligible | Current successes / eligible | Current observed combinations |
| --- | --- | --- | --- |
| benign | 2932/3000 | 3000/3000 | 15/15 |
| quiet-control | 1495/1500 | 1500/1500 | 15/15 |
| quiet-stressed | 1446/1500 | 1500/1500 | 15/15 |

The lower checkout count is established by the native regression. Sequential comparisons on a shared host also reflect changes in available CPU and I/O. The earlier outcomes and exact source identity remain available. [Previous comparison](../pqc-timed-driver-complete-performance/README.md).
