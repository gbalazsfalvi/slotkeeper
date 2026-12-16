# Booking events in Kafka

Open [Slotkeeper](http://127.0.0.1:4208) after starting `./slotkeeper.ps1 distributed-demo` or `./slotkeeper.sh distributed-demo`. In Harbor Works, sign in as **morgan** and select **Activity → Watch Kafka live**. Wait for the live subscription, then use a separate browser profile as **alex** to hold and release an available time. The [live viewer](http://localhost:8087/ui/clusters/slotkeeper/all-topics/slotkeeper.booking-events.v2/messages?limit=100&mode=TAILING) follows new messages. Choose [**Newest**](http://localhost:8087/ui/clusters/slotkeeper/all-topics/slotkeeper.booking-events.v2/messages?limit=100&mode=LATEST) for earlier messages. Expand a row with **+** and select **Value** for the formatted JSON or **Headers** for the schema ID.

![A signed hold expanded in the Kafka viewer](kafka.png)

The [matching search results](explorer.png) show the same hold and cancellation in the first two rows. In this capture the hold has offset 2 and the cancellation has offset 3 on partition 2. Compare the event IDs across the two views. The two older records use the original JSON field order.

## Read the value

An example hold from the contract test looks like this. Time values use UTC. A cancellation shares the correlation ID but has a distinct event ID. The administrator can look up the event ID in **Activity → Event explorer** after indexing.

```json
{
  "eventType": "HOLD_CREATED",
  "room": "Maple",
  "memberReference": "000000000000000000000123",
  "startAt": "2026-01-03T11:00:00Z",
  "endAt": "2026-01-03T11:30:00Z",
  "status": "HELD",
  "schemaVersion": 2,
  "source": "slotkeeper",
  "eventId": "7a59a226-f069-4dc1-9ae2-65c23003ecc1",
  "occurredAt": "2026-01-02T10:00:00Z",
  "correlationId": "ca8cf50f-a8fc-49e7-9e45-8937ed1489db",
  "workspace": "Harbor Works",
  "workspaceId": "0164532d-98a5-43b0-8d1c-081b2670b330",
  "roomId": "2c20c190-2267-4e8e-a6cd-11f8d95655b8"
}
```

- The member reference is a workspace-scoped pseudonym. The key is `workspaceId:memberReference`. The stream excludes usernames, email addresses, signed permits and session credentials. Labels and schedules still reveal activity. Use only synthetic data on a trusted local machine.
- The [capture trigger](../../application/src/main/resources/db/migration/V008__booking_envelopes.sql) records the snapshot during the reservation transaction. Supported transitions are `HOLD_CREATED`, `CONFIRMED`, `CANCELLED` and `EXPIRED`. A rollback discards the snapshot.
- The distributed demo and `events-verify` opt into v2. Earlier rows, seeded history, rejection counters and the original benchmark profiles use `slotkeeper.booking-analytics.v1`. There is no historical backfill. Slot alerts retain their independent release topic.

## Schema and delivery

Open [Schema Registry](http://localhost:8087/ui/clusters/slotkeeper/schemas) in the read-only viewer. The publisher configures `FULL_TRANSITIVE` for `slotkeeper.booking-events.v2-value` and registers the [closed JSON Schema](../../application/src/main/resources/events/booking-v2.json). Both sides look up the exact bundled JSON definition through the [Registry API](https://docs.confluent.io/platform/current/schema-registry/develop/api.html) when connecting. A missing or mismatched contract prevents that connection from consuming or publishing. Established clients cache the ID for their connection. Schema Registry runs inside Compose and stores its state in the broker.

The value is plain UTF-8 JSON. The decimal Registry ID travels in a **custom** ASCII header, `slotkeeper-schema-id`. Use a string or JSON reader. A reader expecting a Confluent binary magic byte and schema prefix needs a different deserializer. The validator supports only the schema constructs used here. Both sides enforce the field list, types, timestamps, status correspondence and 30-minute interval. Consumers check the ID and key. Registry compatibility alone does not roll out readers. A different schema ID requires coordinated readers or a new versioned topic.

```text
Reservation transaction → PostgreSQL snapshot → publisher → slotkeeper.booking-events.v2
                                                            ├─ search group → receipt → Elasticsearch
                                                            └─ risk group   → receipt → assessment → inference
```

| [Consumer group](http://localhost:8087/ui/clusters/slotkeeper/consumer-groups) | Retry topic | Dead-letter topic |
| --- | --- | --- |
| `slotkeeper.search.v2` | `slotkeeper.booking-events.v2.search.retry` | `slotkeeper.booking-events.v2.search.dlt` |
| `slotkeeper.risk.v2` | `slotkeeper.booking-events.v2.risk.retry` | `slotkeeper.booking-events.v2.risk.dlt` |

- A publisher claims due rows for 30 seconds and marks them published after broker acknowledgements. Each worker hosts a consumer for each group. Both groups read the main stream. Each subscribes only to its own retry topic. Three partitions per topic, replication factor one and 24-hour topic retention suit this single-broker demo.
- Each group records a separate receipt against the canonical event ID and JSONB snapshot. Search sets `received`, risk sets `risk_received`. A compare-and-set preserves the original timestamp on repeated delivery. Acknowledging a handoff releases work to existing database-backed processors. Both groups share the worker JVM and PostgreSQL. Elasticsearch and inference failures have their own downstream recovery paths.
- Offsets advance after durable receipt or acknowledged routing. A crash between those steps and the offset commit can duplicate delivery, retries and dead letters. The delivery model is **at least once**. Use the event ID for deduplication and the correlation ID for history. Do not infer business order from arrival order across retries.
- A failed primary JDBC batch sends affected deliveries to the retry topic. Retries run individually with delays of 1, 2 and 4 seconds. `delivery-attempt`, `source-position` and `retry-after-ms` carry the retry number, original partition and offset, and earliest retry time. The consumer seeks back and pauses only the waiting retry partition. Later records on that partition can wait too.
- A fourth failed handoff produces `HANDOFF_EXHAUSTED`. Invalid records go directly to `INVALID_RECORD` and valid but unmatched documents to `SOURCE_MISMATCH`. DLT records contain the source topic and position, group, reason, attempt count and, for validated events, event ID. Input bytes, arbitrary headers and exception text stay out of the DLT.

## Operate and recover

Inspect the [dashboard](http://127.0.0.1:3017/d/slotkeeper-delivery) for group lag, retries, dead letters and outstanding receipts. Retry and dead-letter counts reset on process restart. Pending receipts come from the shared database, so use one replica's reading. Zero Kafka lag can coexist with a failed handoff. Compare the outstanding receipts with pending index and inference work.

Investigate the cause first. For a known failed handoff, check the group and event ID against the trusted outbox and the missing receipt. After repair, requeue only that canonical snapshot for publication. The other group can receive a duplicate. Never replay arbitrary DLT input. There is no automatic DLT replay or general-purpose write access through the viewer. Retained outbox snapshots are required for recovery beyond topic retention.

## Reproduce the checks

Run `./slotkeeper.ps1 events-verify` or `./slotkeeper.sh events-verify`. The [test driver](../../scripts/event_checks.py) requires a fresh, owned project and an empty booking ledger. It submits a signed hold and cancellation, introduces a controlled database failure in the risk path and checks the actual broker records. It removes the temporary fault, redrives the cancellation, checks the search timestamp and sends one malformed fixture record. The demo remains separate. Receipts go under `.local/distributed/`. The launcher tears down the disposable containers and networks and retains named volumes.

### Local results, 16 December 2026

Both runs passed. These measurements preceded the display-only change that puts the event type first in the JSON preview. Each reconciled 1,662 indexed documents against the source, including 160 seed rows, two booking events and 1,500 transport probes. The Registry accepted the unchanged schema and flagged an integer room label as incompatible in the compatibility check. Risk recovered on attempt three for the hold. Search indexed the cancellation while risk was unavailable. Four failed risk attempts produced a dead letter. Republishing the canonical cancellation preserved the first search receipt. Each group emitted a sanitized dead letter for the malformed record.

The [comparison](../../scripts/contract_perf.py) injects six sequential 250-row batches directly into the outbox in v1, v2, v2, v1, v1, v2 order. The table shows the median of three **per-batch p95** times for each transport. Handoff runs from enqueue to the last required database receipt. V1 needs one receipt and v2 needs both. The JSON values measured 497 and 499 bytes versus 36 bytes for a UUID, excluding keys, headers and broker overhead.

| Run | UUID handoff | JSON handoff |
| --- | ---: | ---: |
| [Initial individual writes](individual.json) | 151.18 ms | 1607.55 ms |
| [Batched writes](batched.json) | 113.01 ms | 509.31 ms |

The second implementation batches primary receipts per partition, polls up to 128 records and claims up to 512 outbox rows. Retry receipts stay individual. The JSON path still costs more in these samples. The measurements include polling, validation, broker delivery and database work. The baseline also moved between runs. They cannot isolate the cost of serialization, establish a service level or predict interactive booking latency. The final index and assessment times are recorded separately in both files.
