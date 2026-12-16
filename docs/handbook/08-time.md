# When does a hold expire?

The schedule uses the workspace’s calendar. Transactions use a database decision timestamp. Network deadlines use elapsed time. Each answers a different question about the same request.

![A 10:00 slot held at 09:58:30 expires at the start. The timeline is schematic.](figures/time.svg)

## A precise boundary

```
deadline = min(createdAt + 120 seconds, startAt)
live(t)  = status is HELD and t < deadline
```

At equality the hold is expired. A request that entered a queue before the deadline can still lose the right to confirm while it waits. The authoritative sample follows acquisition of the relevant locks. Waiting for the cleanup task would make the policy depend on scheduler delay.

## A clock that cannot undo expiry

The persisted clock fence prevents a later decision from observing an earlier instant. During a backward wall-clock correction, decision time may pause. A two-minute decision window can therefore last longer than two physical minutes. A browser countdown is advisory.

Select today through the next six local dates, daily from 09:00 through 16:30 at half-hour boundaries. Keep the UTC instant and workspace zone together. A local date controls the confirmation quota even when its offset differs from the browser’s.

---

[DatabaseTime.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/DatabaseTime.java) · [V002](../../application/src/main/resources/db/migration/V002__durable_decision_clock.sql) · [DatabaseTimeTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/DatabaseTimeTest.java) · [BookingPolicyTest.java](../../core/src/test/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/BookingPolicyTest.java)
