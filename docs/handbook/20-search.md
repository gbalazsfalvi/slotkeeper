# Rebuilding search without guessing

The event explorer is a searchable projection. It combines committed transitions with best-effort counters for rejected attempts. A worker can reconstruct retained documents from PostgreSQL without asking the booking API to repeat any action.

![A rebuild prepares the next generation before switching the public alias.](figures/search.svg)

## What happens to a partial bulk success?

The writer uses stable document IDs and checks the result for each item. A successful transport response alone is insufficient. Individual successes can advance. Transient failures remain pending. A repeated permanent mapping failure can mark the row failed. Replaying a successful document under its original ID converges on one document.

## Reconciliation after a rebuild

A database advisory lock serialises writers and rebuilds across JVMs. Arrivals remain pending while the lock is held. Inspect the new generation, its refresh and the alias, then wait for the pending backlog. Compare fields against a quiescent source. A count match alone can hide a wrong workspace or timestamp.

The active projection has a 30-day horizon. Old generations may remain for diagnosis. Switching back without reconciling newer events risks stale results. Historical index disposal requires a separate retention decision. The business event ledger remains distinct.

---

[SearchIndex.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/SearchIndex.java) · [Rejections.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Rejections.java) · [backlog.py](../../scripts/backlog.py) · [resilience.py](../../scripts/resilience.py)
