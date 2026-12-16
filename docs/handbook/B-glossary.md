# A vocabulary for incident reviews

The same word can describe different guarantees. In particular, a successful broker acknowledgement, an HTTP receipt and an indexed document are three distinct observations.

| Term | Precise meaning in this system |
| --- | --- |
| Assignment | The slot’s current link to a reservation. Historical attempts remain after the link changes. |
| Decision time | The nondecreasing database timestamp used for booking rules. Physical timeouts use elapsed time separately. |
| Grant | The issuer’s durable approval of one typed intent. Its charge can outlive a failed booking attempt. |
| Permit | The signed, expiring representation of that authority. A renewal can carry the original nonce. |
| Redemption | The receiver’s unique record that an issuer and nonce were used in a committed booking. |
| Command receipt | The link between an actor’s scoped retry identity, its request fingerprint and the reservation. |
| Outbox | Durable work captured with a business transaction. A lease gives one publisher a bounded opportunity to send it. |
| Consumer receipt | Database evidence that a specific downstream purpose accepted an event. An offset instead tracks a group’s next position on a partition. |
| Dead letter | A sanitised record of an invalid delivery or exhausted handoff. Its coordinates help an operator locate the event. |
| Projection | A derived view with its own freshness boundary. Rebuilding search does not replay a reservation command. |
| ECDF | Empirical cumulative distribution function. The fraction of reference observations at or below a score. |
| Recall at k | Fraction of labelled positives included in the first k ranked entries. Precision instead divides hits by the number selected. |

---

[Admission](../ADMISSION.md) · [Delivery](../booking-events/README.md) · [Ranking](../distributed/README.md)
