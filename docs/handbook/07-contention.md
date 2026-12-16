# A proof sketch for the last slot

Assume two otherwise valid fresh requests target the same future slot. Both have different retry keys and permits. A preliminary availability read can succeed twice. The important observation happens after the contested row is locked.

![A serial history for competing requests. The first transaction commits a live assignment.](figures/race.svg)

## Why two live owners cannot result

1. Each writer reaches the same slot row through its scoped identity. The actor guard serialises quota decisions for an actor. It cannot alone order two different actors.
2. The slot lock orders the two assignment decisions. A transaction waiting for that lock must inspect the assignment it acquires and lock an existing reservation before taking decision time.
3. If A commits a still-live assignment, B must reject it as occupied. If A rolls back there is no effect to conflict with. If A has expired by B’s decision time, B may replace it without overlapping live ownership.
4. A delayed cancellation clears only an assignment matching the expected reservation. It cannot detach a successor.

> Bound of the argument · A timeout can end a request without a successful booking. This establishes safety. Fairness remains unproven. The ordering assumes all writers acquire the shared slot and preserve the scoped assignment constraints.

---

[JdbcBookingTransaction.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/JdbcBookingTransaction.java) · [JdbcBookingUnitOfWork.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/JdbcBookingUnitOfWork.java) · [PostgresBookingTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/persistence/PostgresBookingTest.java)
