# Who owns the last slot?

Two people can see the same room as available. Both can receive valid, signed permission to try. Only one can leave the transaction with the slot. The distinction between permission and ownership is the central design decision in Slotkeeper.

![A signature, a transaction and an assessment answer different questions.](figures/authority.svg)

## A running example

Alex selects Maple for tomorrow at 09:00 in Harbor Works. Bea sees the same availability through a second receiver. A successful response for Alex disappears in transit. By the time Alex retries, Bea has received a conflict and the search index still shows no hold.

All three observations can be correct. The committed assignment decides capacity. The receipt resolves Alex’s uncertainty. The index is allowed to be late. An anomaly score has no standing in any of these decisions.

> Design test · Remove the broker, the search service and the model. A committed reservation must still be discoverable through its authorised booking read. A new signed hold still needs the issuer and the database.

## Scope of the argument

This book examines a synthetic, single-host system with multiple processes. The concurrency arguments assume the documented PostgreSQL constraints and that every writer follows the locking protocol. The measurements describe specific builds and workloads. Production availability and the intent of real people remain outside the evidence.

---

[ReservationService.java](../../core/src/main/java/io/github/gbalazsfalvi/slotkeeper/core/reservation/ReservationService.java) · [SignedHoldCreation.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/admission/SignedHoldCreation.java) · [Assessments.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Assessments.java)
