# How to change the design

The repository started with a modular booking application. Later changes added a separate signer and independent analytics workers without moving slot allocation out of its transaction. Each extension should preserve a named invariant.

## Migration map

| Version | New responsibility | Regression to exclude |
| --- | --- | --- |
| V001 | Ownership, assignments, sessions, guards and receipts | A foreign or duplicate write gains capacity. |
| V002 | Durable booking clock | A clock regression revives an expired hold. |
| V003–V004 | Grants, redemption and bounded cleanup | A nonce redeems twice or cleanup erases live protection. |
| V005 | Watches and release outbox | A prior assignment releases its successor’s watch. |
| V006–V007 | Analysis, reviews and split worker operation | A derived failure changes a booking or a stale result overwrites a decision. |
| V008 | Optional JSON snapshots and separate delivery receipts | A v1 pointer accidentally releases v2 risk work. |

## Change protocol

Add the next Flyway migration. Preserve committed checksums. Test an existing volume and an empty volume separately. Introduce readers capable of handling the intended version before enabling new writers. Drain pending work before retiring a reader or stopping a topic. Restoring an older executable does not reverse a committed database change.

For a new decision record, state the problem, options, chosen boundary, observable trade-off and a condition for revisiting it. The next production design would need an explicit key-rotation procedure, broker access policies, a retention owner, redundancy and recovery objectives tested against realistic load.

---

[Decisions](../../docs/decisions/README.md) · [V006](../../application/src/main/resources/db/migration/V006__intelligence.sql) · [V007](../../application/src/main/resources/db/migration/V007__distributed_analytics.sql) · [V008](../../application/src/main/resources/db/migration/V008__booking_envelopes.sql)
