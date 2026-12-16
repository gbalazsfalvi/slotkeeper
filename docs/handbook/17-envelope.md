# A readable booking event

New distributed-demo transitions carry a snapshot captured inside the booking transaction. The room name describes the time of the event. A later rename cannot rewrite that value.

## Three identities, one record

| Field | Role |
| --- | --- |
| eventId | One transition. Idempotent projection and cross-view lookup. |
| correlationId | The reservation shared by hold, confirmation or release. |
| workspaceId and memberReference | The partition key joins these fields with a colon. The member reference is a scoped pseudonym. |
| eventType and status | HOLD_CREATED yields HELD. CONFIRMED, CANCELLED and EXPIRED use their matching statuses. |
| room, roomId and workspace | Readable labels plus stable identities. |
| occurredAt, startAt and endAt | UTC event time and the reserved half-hour. |
| source and schemaVersion | slotkeeper and 2. Schema version in the payload is distinct from the Registry ID. |

## Compatibility is a two-part test

The producer registers the closed JSON Schema under `slotkeeper.booking-events.v2-value` with FULL_TRANSITIVE compatibility. Plain JSON remains readable in the Value tab. A custom decimal `slotkeeper-schema-id` header carries the Registry ID. A standard binary-framed reader needs an adapter.

Consumers also look up the exact bundled definition. A compatible new definition can still have an ID unknown to running readers. Coordinate reader support or publish on a new topic. The compatibility check alone cannot prove that a rollout will work.

---

[BookingContract.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingContract.java) · [BookingRegistry.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingRegistry.java) · [BookingWire.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingWire.java) · [V008](../../application/src/main/resources/db/migration/V008__booking_envelopes.sql)
