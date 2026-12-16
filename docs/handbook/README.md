# Slotkeeper engineering handbook

[Offline reader](index.html) · [Print edition](slotkeeper-handbook.pdf) · [Code, routes, migrations and test atlas](atlas.md) · [Rebuild and review](../../scripts/handbook/README.md)

The local system at revision **e95f56f**, December 2026. Open the downloaded HTML in a browser to search with **/**. Source links work in the checkout. The PDF has a linked contents page. Each chapter below is also readable directly in Git.

## System map

- [01 · Who owns the last slot?](01-authority.md)
- [02 · Where a request travels](02-topology.md)
- [03 · The code behind the process map](03-code.md)
- [04 · A five-minute system tour](04-walkthrough.md)

## Booking correctness

- [05 · What a reservation can become](05-lifecycle.md)
- [06 · Keys that preserve history](06-data.md)
- [07 · A proof sketch for the last slot](07-contention.md)
- [08 · When does a hold expire?](08-time.md)
- [09 · The response that never arrived](09-receipts.md)

## Authority and trust

- [10 · One intent, two commits](10-permits.md)
- [11 · Four limits, four different costs](11-budgets.md)
- [12 · A map of trust and failure](12-trust.md)

## Browser and API

- [13 · Recovering a session safely](13-browser.md)
- [14 · A client contract for booking](14-commands.md)
- [15 · Which view should I trust?](15-queries.md)
- [16 · When a room opens again](16-alerts.md)

## Event delivery

- [17 · A readable booking event](17-envelope.md)
- [18 · When one consumer falls behind](18-groups.md)
- [19 · A failed handoff in slow motion](19-recovery.md)
- [20 · Rebuilding search without guessing](20-search.md)

## Decision support

- [21 · From transitions to nine numbers](21-windows.md)
- [22 · Why two scores disagree](22-inference.md)
- [23 · How twenty reviews are allocated](23-ranking.md)
- [24 · Two administrators, one decision](24-review.md)

## Experimental evidence

- [25 · What counts as evidence?](25-method.md)
- [26 · The signature and the budget](26-admission-study.md)
- [27 · How much work follows a commit?](27-delivery-study.md)
- [28 · When more detections cost more](28-model-study.md)

## Operations and change

- [29 · Choose a runtime deliberately](29-launch.md)
- [30 · Find the last durable fact](30-triage.md)
- [31 · How to change the design](31-evolution.md)
- [32 · How to challenge these claims](32-verification.md)

## Appendices

[A · System map](A-system.md) · [B · Glossary](B-glossary.md)

## Companion material

[Contract examples](../API.md) · [Decisions](../decisions/README.md) · [Threat model](../THREAT_MODEL.md) · [Signed admission](../ADMISSION.md) · [Alert observations](../evidence/slot-alerts/README.md) · [Event receipts](../booking-events/README.md) · [Distributed experiments](../distributed/README.md) · [Observed checks](../DELIVERY.md)
