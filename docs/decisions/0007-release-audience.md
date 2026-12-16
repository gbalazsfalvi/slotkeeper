# 0007 · Resolve a release against a specific watched assignment

**Status** Accepted, local alert pipeline.

## Problem

An owner releases a slot. Another member immediately takes it. A broker outage delays notification. Which watcher should receive which fact?

## Decision

Bind each subscription to the observed assignment. Order registration and release with the existing slot lock. Insert a release signal inside the booking transaction when an audience exists. Use the slot UUID as the partition key and committed release event UUID as the pointer. Resolve pending watches and active membership in PostgreSQL at delivery. Apply and retire together. Re-evaluate the current assignment on inbox read.

## Alternatives and pressure points

Publishing a recipient list would freeze an audience that could lose access before delivery. Polling availability alone could miss a short release interval. A reservation queue with priority would change who can claim capacity and introduce a fairness policy. The present design offers information only.

## Acceptance example

1. Member B watches A’s reservation R1. The broker becomes unavailable.
2. A cancels and C reserves the same time as R2.
3. B registers a replacement watch. It receives a new watch ID.
4. Redelivery of R1's release must not satisfy the replacement watch for R2. A stale dismissal cannot delete that replacement either.

The [alert contract](../SLOT_ALERTS.md) and [outage observations](../evidence/slot-alerts/README.md) describe the checks. Revisit the pointer boundary for an external notification service that cannot share database access. It would need explicit audience validation and its own privacy and deduplication contract.
