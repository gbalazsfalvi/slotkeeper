# 0008 · Split booking delivery by consumer purpose

**Status** Accepted for distributed-demo and events-verify. Historical v1 studies keep their original profile.

## Problem

A single UUID and one receipt kept the transport small. It made a booking hard to inspect in Kafka and tied two downstream purposes to the same handoff. A failed risk receipt should not block an otherwise healthy search projection.

## Decision

Capture a versioned booking snapshot in the business transaction. Keep the existing release pointers and aggregate observation path separate. Register the v2 JSON contract in the local Schema Registry. Send readable JSON with a decimal schema ID header. Run a search group and a risk group, each with a separate retry and dead-letter topic. Each acceptance checks the canonical snapshot and sets one database receipt conditionally.

| Failure interval | Possible duplicate or delay | Recovery invariant |
| --- | --- | --- |
| Outbox lease through publication | An acknowledgement can be lost | Republish the same event identity once the lease permits. |
| Receipt through offset commit | Kafka can deliver the record again | A completed receipt retains its original timestamp. |
| Failure routing through offset commit | A retry or dead letter can repeat | Preserve source coordinates. Do not equate four scheduled attempts with a global duplicate bound. |
| Successful scope plus exhausted scope | One group has no receipt | Repair the cause and redrive the canonical row. A prior receipt survives. |

## Alternatives and consequences

A single shared group divides messages among members. It does not fan each transition out to both purposes. A binary Registry envelope would make generic string inspection less convenient. The custom header requires explicit reader support. Full transitive compatibility does not guarantee that a reader pinned to one schema ID will accept the next one.

The [measured handoff comparison](../booking-events/README.md) records real additional work. Both groups still depend on shared storage. Revisit independent databases or a durable change stream if those workloads need independent failure domains or longer replay horizons. Define order requirements before attempting a migration. Retry topics permit reordering.
