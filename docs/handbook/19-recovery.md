# A failed handoff in slow motion

Suppose the search receipt succeeds while the risk receipt fails. The cancellation is already committed. Recovery should allow risk work to resume without moving the search timestamp or triggering another cancellation.

![Backoffs are minimum delays between attempts. A fourth failed handoff goes to the group DLT.](figures/failures.svg)

## Routing rules

Each group appends its role and `.retry` or `.dlt` to `slotkeeper.booking-events.v2`. A failed primary JDBC batch can move several records into retry. Each retry runs individually. The consumer pauses only the waiting retry partition. Later records on that partition can still wait.

Missing schema IDs, malformed bodies and invalid keys lead to INVALID_RECORD. A valid but unmatched document leads to SOURCE_MISMATCH. Exhaustion produces HANDOFF_EXHAUSTED. The dead letter contains coordinates, group, reason and attempt count. Validated deliveries can include the event ID. Raw input stays out.

## Recovery drill

On the disposable fixture, repair the injected failure and requeue the canonical outbox snapshot. Verify both receipts and an unchanged first search timestamp. The consumer may see duplicates. Automatic DLT replay is disabled. Never treat arbitrary DLT content as a command to create a booking.

---

[DeliveryPlan.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/DeliveryPlan.java) · [BookingWireTest.java](../../application/src/test/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingWireTest.java) · [event checks.py](../../scripts/event_checks.py) · [Runbook](../../docs/booking-events/README.md)
