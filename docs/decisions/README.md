# Decision notes

These notes cover the original v1 design and the later local extensions. **Accepted** describes a design decision; it does not mean its integrated verification has passed. Observed results belong in [DELIVERY.md](../DELIVERY.md).

| Decision | Topic |
| --- | --- |
| [0001](0001-modular-monolith.md) | A modular monolith with a framework-free domain |
| [0002](0002-postgresql-authority.md) | PostgreSQL owns capacity, expiry time and durable retries |
| [0003](0003-server-sessions-and-current-scope.md) | Shared server sessions with current scoped authority |
| [0004](0004-independent-evidence-and-teaching.md) | Independent observed evidence and a separate teaching artifact |
| [0005](0005-durable-booking-time.md) | Durable nondecreasing booking time under clock regression |
| [0006](0006-independent-admission.md) | Separate grant and booking transaction boundaries |
| [0007](0007-release-audience.md) | Assignment-scoped alert audience and current availability |
| [0008](0008-delivery-receipts.md) | Schema-aware JSON and independent Kafka consumer receipts |
| [0009](0009-advisory-scoring.md) | Advisory model scores, review budgets and human decisions |
