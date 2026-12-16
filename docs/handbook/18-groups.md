# When one consumer falls behind

The search and risk pipelines need to make progress independently. Both subscribe to the same three-partition topic. Each worker hosts one consumer in each group. Group offsets measure delivery, while database receipts release downstream work.

![The two receipts live on one analytics row. Either may arrive first.](figures/groups.svg)

## Producer and reader protocol

The publisher leases up to 512 due rows for 30 seconds. It sends outside the claim transaction and records publication after broker acknowledgements. A crash in that gap can duplicate records. The lease permits another attempt.

The primary consumer polls up to 128 records, validates the schema and key, then batches receipts by partition. It compares event ID and JSONB snapshot. A matching completed receipt is a replay. A different snapshot cannot unlock the stored event.

## What zero lag actually means

Offsets advance after durable handoff or acknowledged failure routing. Zero lag can coexist with a dead letter, a pending search write or unavailable model inference. Inspect the specific receipt before the downstream backlog.

> Boundary · The groups have separate offsets and retry topics. Their processes and database are shared. Neither Elasticsearch writes nor model calls are participants in a Kafka transaction.

---

[BookingPublisher.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingPublisher.java) · [BookingSubscriber.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/BookingSubscriber.java) · [Assessments.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/Assessments.java) · [SearchIndex.java](../../application/src/main/java/io/github/gbalazsfalvi/slotkeeper/intelligence/SearchIndex.java)
