# Decision-clock connection reuse: selected diagnostic

This is a **single before/after diagnostic**, not the three-seed acceptance comparison. Both processes used ML-DSA-65 with the approval budget, seed `2026111903`, fresh owned PostgreSQL fixtures, the original warmup, arrivals, resources, deadlines, retry policy and completion fences. The order was before, then after; it was not randomized or repeated. Shared-host variation remains possible.

The original distribution's **100 JAR hashes** match the [preserved original inventory](../pqc-admission-fenced/comparison/recovery-provenance.json). Between the two diagnostic distributions, only `application-0.1.0-plain.jar` differs. The issuer, signature protocol, load driver and other 99 artifacts are byte-identical. The product change reuses independent clock connections and supplies their ownership/closure.

| Observation | Original distribution | Connection-reuse distribution |
| --- | --- | --- |
| Benign success | 200/200 | 200/200 |
| Benign offered-arrival p95 | 830.37 ms | 90.60 ms |
| Benign booking-stage mean | 88.50 ms | 24.63 ms |
| Benign signing-stage mean | 1.57 ms | 1.48 ms |
| Quiet control success | 100/100 | 100/100 |
| Quiet success under Harbor pressure | 83/100 | 100/100 |
| Quiet stressed offered-arrival p95 | 5003.52 ms | 3494.33 ms |

The quiet stressed latency remains substantial after reuse. This is an end-to-end observation with the same shared load-generator queue; it must not be presented as an isolated server response time or complete workspace resource partition. The original samples do not contain enough dispatch/packet traces to assign a unique cause to every missed deadline.

An independent real-PostgreSQL regression records backend PIDs inside clock updates: 40 observations used 40 physical backends before the correction and one afterward. Every returned time still comes from an independently committed database update; no time value is cached. A full primary business pool cannot starve the separate clock source. [Regression source](../../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/DatabaseTimeTest.java)

Observed database-session counter deltas for setup plus each workload were 316/200/350 before and 2/0/19 after, respectively. These catalog counters include untimed session preparation and can reflect statistics-flush timing. They are not exact counts of timed connections or wire packets.

[Before export](before.json) and [after export](after.json) preserve the original typed samples, stage observations, exact loaded artifact inventories and timestamps. Their `checkoutInputSha256` fields are both `c5fd043a8367b181412783e8df7df289a527c9eec6e82edac8a670192b067bd4`: the checkout already held the correction while the before process explicitly loaded the preserved old distribution. The artifact inventory, rather than that checkout field alone, identifies the code actually loaded. Later test formatting changed the checkout byte identity without changing product behavior.

No performance outcome was retried or selected from multiple pairs. The earlier empty prototype directory failed on Windows wildcard-path construction before any fixture/workload; it has no completed diagnostic report and remains private/incomplete. Complete frozen acceptance observations are recorded separately.

Only these typed JSON exports are copied; private fixture directories, keys, cookies, permits and process output are excluded. [Exact-byte inventory](sha256sums.txt) covers the snapshot.
