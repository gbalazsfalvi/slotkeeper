# When a room opens again

A watch refers to the assignment currently blocking a time. It confers no priority. The audience and current availability are resolved in PostgreSQL, so a delayed message cannot promise a free room.

![A cancellation commits while the broker is unavailable. The durable signal survives.](figures/alert.svg)

## The small message is intentional

A release with a pending audience creates a transactional outbox row. The key on `slotkeeper.slot-released.v1` is the slot UUID. Its value is the event UUID. The consumer applies the signal and retires the matching outbox entry together. An offset replay cannot apply a retired entry again.

## Private inbox

Use `POST slot-alerts` with roomId and startAt for another person’s live assignment. Repeating a watch on the same assignment returns the same ID. `GET slot-alerts` includes up to eight future items. Use `POST slot-alerts/{id}/dismiss` with an empty object to dismiss the specific watch.

WATCHING means the assignment still stands. PENDING means release awaits delivery. OPEN and TAKEN reflect the current read after delivery. A closed room can be UNAVAILABLE. A replacement assignment receives a different watch identity.

---

[SlotAlertStore.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/SlotAlertStore.java) · [AlertDelivery.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/alerts/AlertDelivery.java) · [ReleaseOutbox.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/persistence/ReleaseOutbox.java) · [SLOT ALERTS.md](../../docs/SLOT_ALERTS.md)
