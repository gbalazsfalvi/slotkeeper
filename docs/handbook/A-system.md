# From the browser to the workers

![Distributed runtime. Arrows trace selected requests, writes and data flows. The gateway balances two receivers. The issuer and booking processes use separate database roles.](figures/system.svg)

## Paths omitted for clarity

Receivers also handle slot alerts. That audience-specific path uses a separate release topic. Rejection counters and earlier snapshots remain on the v1 pointer stream. Search and risk read the registered contract and commit independent receipts. The monitoring plane observes these actors without granting reservation authority.

---

[Distributed profile](../../compose.distributed.yaml) · [Event overlay](../../compose.events.yaml) · [Metrics](../../compose.metrics.yaml) · [Viewer](../../compose.kafka-ui.yaml)
