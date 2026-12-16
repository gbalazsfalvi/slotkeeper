# From transitions to nine numbers

An expired hold should contribute to a window only when its originating hold belongs to that window. Counting terminal events independently would attribute yesterday’s decisions to today’s workload.

## Definition of the cohort

For a workspace member and observation second t, keep events with `t − W < time ≤ t`. Build the set of reservations created in that interval. Intersect the expiry, confirmation and cancellation sets with those IDs. A confirmed booking can later be cancelled, so those two counts need not be disjoint.

| Position | Quantity | Interpretation |
| --- | --- | --- |
| 1–4 | Holds, expired, confirmed, cancelled | Distinct reservation IDs after cohort matching |
| 5–6 | Repeats, rooms | Holds minus distinct slots, then distinct rooms |
| 7 | Rejected | Sum of four supported rejection counters |
| 8–9 | Mean gap, gap deviation | Sorted creation times, in seconds, using population variance |

## Worked hour

Three holds start at seconds 100, 160 and 280 of the observation hour. Two use the same slot, all use one room. Suppose the first is cancelled and the next two expire within the hour. Four rejected attempts are also observed.

```
gaps = [60, 120]        mean = 90        deviation = 30
vector = [3, 2, 0, 1, 1, 1, 4, 90, 30]
```

The worker retains ten-minute, hourly and 24-hour views. The hourly vector feeds inference. A late event can change subsequent OBSERVED rows within the horizon. An already opened case keeps its evidence. Lost unflushed counters limit what can be reconstructed.

---

[Behaviour.java](../../analytics/src/main/java/io/github/gbalazsfalvi/slotkeeper/analytics/Behaviour.java) · [Features.java](../../analytics/src/main/java/io/github/gbalazsfalvi/slotkeeper/analytics/Features.java) · [Assessments.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Assessments.java) · [BehaviourTest.java](../../analytics/src/test/java/io/github/gbalazsfalvi/slotkeeper/analytics/BehaviourTest.java)
