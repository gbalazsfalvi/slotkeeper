# Booking Intelligence

An optional local operator console for the signed room-booking application. See the [study](STUDY.md), [protocol](PROTOCOL.md) and [operational rehearsal](REHEARSAL.md).

## Quick start

Use the repository's existing Java 21, Node 24, Python 3.11+ and local Docker Desktop setup. Windows uses PowerShell 7.4+ and python on PATH. Linux uses Bash and python3. The browser test requires the Playwright Chromium version from web/package-lock.json. With web dependencies installed, run `cd web` and `npx playwright install chromium` once if it is missing. Use synthetic data only.

| Action | PowerShell | Bash |
|---|---|---|
| Launch the separate demo | `./slotkeeper.ps1 intelligence-demo` | `./slotkeeper.sh intelligence-demo` |
| Verify with fresh containers | `./slotkeeper.ps1 intelligence-verify` | `./slotkeeper.sh intelligence-verify` |
| Reproduce experiment 02 | `./slotkeeper.ps1 intelligence-benchmark` | `./slotkeeper.sh intelligence-benchmark` |
| Measure fresh signed writes | `./slotkeeper.ps1 intelligence-measure` | `./slotkeeper.sh intelligence-measure` |
| Stop the demo | `./slotkeeper.ps1 intelligence-down` | `./slotkeeper.sh intelligence-down` |

The isolated Compose project uses loopback ports 4196 for the app, 55429 for its own database and 5619 for Kibana. Verification uses 4197, 55430 and 5620. The paired write measurement also reserves 4198 for the second receiver. Run it separately from verification. The regular launcher and database stay independent. The demo retains project volumes, sessions and review history across restarts. Fixture event IDs are stable for a given hour. Verification stops its own containers in a finally block and preserves owned volumes. Reports with unique names and checksums go to the ignored .local/intelligence-runs directory.

1. Open [the demo](http://127.0.0.1:4196) and select the **morgan** fixture on the sign-in form.
2. Choose **Activity → Intelligence**. The first illustrative history comes from [synthetic observations](../../intelligence/seed.sql). Seed rows go to the analytics outbox without creating fake business reservations or signed approvals.
3. Open **Investigations**. Compare the three scores, expand **Why these scores?**, then inspect the preceding hour. Start a review and close it with a disposition. **Model observations** includes members who did not trigger a rule alert.
4. Sign in as **alex** in a second browser, make a real hold, and release it. Refresh the admin console. Use the full 24-character member reference in **Event explorer**. Rejections appear after the minute closes.
5. The [operator dashboard](http://127.0.0.1:5619/app/dashboards#/view/slotkeeper-operations) is separate. Its saved objects come from [operations.ndjson](../../intelligence/operations.ndjson). The first sample takes about 15 seconds.

**Deployment boundary.** Single local analytics worker, one private Kafka broker, one Elasticsearch node and an internal model service. The loopback Kibana viewer has no application authorization and Elasticsearch security is disabled in this isolated synthetic profile. Anyone with local Kibana access can inspect its cluster. Never expose it publicly or through a shared tunnel. The app supplies workspace-scoped administration. Kibana is for the machine operator only.

## Reports

The benchmark writes a portable HTML view alongside the JSON. To rebuild the [two-run comparison](results.html) from the committed reports, run `python scripts/intelligence_report.py` from the repository root. See the [desktop overview](overview-1440.png), [case](review-1440.png), [event search](events-1440.png) and [mobile review](review-390.png).

## Data flow

```mermaid
flowchart LR
  A[Signed hold] --> P[(PostgreSQL)]
  P --> O[Transactional outbox]
  O --> K[Kafka UUID pointers]
  K --> I[Validated receipt]
  I --> E[(Elasticsearch alias)]
  I --> W[Rolling Java windows]
  W --> R[Rules and fuzzy]
  R --> C[(Assessment and decision trail)]
  W --> F[Isolation Forest]
  F --> C
  C --> H[Workspace admin API]
  E --> H
  H --> U[React]
  E --> B[Local Kibana]
```

- **Capture.** V006 is additive. On explicitly opted-in connections the booking event trigger writes a scoped UUID pointer and the dimensions needed for reconstruction in the same PostgreSQL transaction. No broker or model call occurs during a booking. An invalid local database constraint can still abort a transaction. The original slot alert outbox remains independent.
- **Denials.** Only four allowlisted, authenticated hold failures are eligible. Exact-minute counters are capped at 60 per workspace/member/code. Each process holds at most 2,048 open buckets. Membership is checked again on flush. These approximate counters can lose samples at shutdown or on failed flush.
- **Transport.** The three-partition topic slotkeeper.booking-analytics.v1 uses 24-hour broker retention and a dedicated consumer group. Payloads contain only an event UUID, keyed by workspace and a scoped hashed member reference. A short database lease permits redelivery until receipt. The consumer checks the stored key binding and persists receipt before committing the offset. Malformed pointers leave a partition/offset quarantine entry. Unknown or outdated pointers create no event.
- **Read model.** Stable document IDs make redelivery idempotent. Inspect individual bulk results. A repeated permanent mapping error marks the row failed. Transient errors retain the work. On alias loss the single writer replays the last 30 days into a fresh strict index, refreshes it and publishes the alias. Outbox rows remain the retained source even after indexing. Live bulk writes require the alias. The database activity page remains available during a search outage.
- **Scoring.** A separate executor reads delivered events, computing three trailing windows at event-time resolution of one second. A late observation updates later unflagged snapshots within the scoring horizon. An open or closed review freezes its evidence. Score enrichment retries independently using only a nine-number vector. The trained model is rebuilt from the same seed at container startup, without loading an external serialized object.
- **Review.** An atomic compare-and-set by workspace, case, expected version and state inserts one audit decision in the same transaction. An operator never mutates the booking. Delivery retries and model enrichment cannot overwrite a disposition. The retention sweep removes expired analytics data and dependent reviews after 30 days. It does not erase the existing business ledger.

## HTTP contract

All paths below start with `/api/workspaces/{workspaceId}`. Current active admin membership is checked on every request. Authenticated members without the role receive 403, missing membership or foreign case IDs receive 404. Mutation requires the usual session CSRF token. Unsupported filter values return 400, stale review transitions return 409 and unavailable search returns 503.

| Method and suffix | Result |
|---|---|
| GET /analytics | Enabled flag, worker status, pending and failed counts, last indexing time, active review count and 24-hour aggregations. A stale summary is explicit. |
| GET /events | Up to 25 rows ordered by event time and stable ID. Optional room UUID, exact member reference, kind, outcome (APPLIED or REJECTED), ISO UTC from/to and zero-based page (0–398). The table may move as new events arrive. |
| GET /investigations | Up to 20 alerts, with optional observations=true for rule negatives. Includes frozen features, model versions, explanations, score and current review state. |
| POST /investigations/{id}/decisions | JSON with version 0 and action START, then version 1 and action EXPECTED, SUSPICIOUS or INCONCLUSIVE. Returns updated state and version. |

Kibana samples aggregate lag, pending writes, quarantined records, event volume, mean model round trip and counter losses. A lag of -1 indicates unknown state. The API never accepts arbitrary search queries or index names.

## Architectural trade-offs

PostgreSQL keeps review correctness and handles the short indexed member window. Elasticsearch takes the mixed activity queries, aggregations and exploration. Reindexing does not reconstruct human decisions. Kafka decouples transport from optional consumers and demonstrates replay, at the cost of more components than a small calendar would normally need. This worker is embedded in the application and shares its database pool. It is not a claim of independent autoscaling or production high availability.

The demo deliberately does not automate sanctions, train on investigator decisions, expose identifying data to the forest, or infer fraud from one member's score. See [the measured limitations](STUDY.md).
