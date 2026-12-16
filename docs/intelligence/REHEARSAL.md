# Intelligence · Local verification

**16 December 2026** · Windows, Docker Desktop, synthetic accounts only. See the [walkthrough](README.md), [statistical study](STUDY.md) and [offline results](results.html).

## 1 · Operational evidence

[Raw checks and receipt timings](rehearsal.json) · [Paired fresh writes](pairs.json)

| Observation | Result | What was actually exercised |
|---|---|---|
| Scoped administration | PASS | A member was denied access, including a member who administers a different workspace. Foreign case lookups returned 404. |
| Review race | PASS | Two independent administrator sessions tried version 0. One succeeded, one received 409. Closing the case added a second audit entry. |
| Replay | PASS | The outbox was redelivered. The closed disposition and exactly two decisions survived. |
| Kafka unavailable | PASS | With the broker stopped, a signed hold and cancellation succeeded. A conflicting member received a controlled rejection. |
| Elasticsearch unavailable | PASS | Fresh signed acquisition and release succeeded with the node stopped. |
| Model unavailable | PASS | Fresh signed acquisition and release succeeded with the forest stopped. |
| Recovery | PASS | After catch-up, deleting only the temporary rehearsal index led to automatic reconstruction of 167 searchable documents. |
| Retry semantics | PASS | The same accepted idempotency key recovered the original hold after cancellation and two application restarts. No new business events resulted. |
| Browser | PASS | Chromium at 1440 and 390 CSS pixels rendered overview, investigations and unflagged observations. Selecting expired holds filtered the event list. No page-level horizontal overflow. |

The initial synthetic load contains 160 event rows for 21 fictional member-hours. It generated five rule cases and 16 observations. The rehearsal adds six real business transitions and one closed rejection bucket. Index document counts represent events and buckets, not request counts. The check compares document counts after recovery. It is not a byte-for-byte proof of index equivalence.

The first development launch exposed a missing package in the explicit Spring component scan. None of the 160 events was delivered. After registering the package, all 160 were delivered, indexed and evaluated. The driver now checks database watermarks and forest completion rather than trusting container health. A second cold-start issue caused an initial retention warning before the metrics index existed. The sweep now checks for that index first.

## 2 · Two different latency questions

### What does a fresh signed write cost?

The measurement used separate receiver JVMs with and without intelligence on one host. The same synthetic member requested the same available room and time on both receivers, using independent idempotency keys and releasing each hold. Request order alternated. The issuer, session database, approval budget and signing algorithm stayed the same. Two warm-up pairs preceded sixteen measured pairs. The run asserted 72 successful business transitions and exactly 36 captured transitions on the opted-in receiver.

| Measurement | Observed |
|---|---:|
| Off median | 126.906 ms |
| On median | 101.892 ms |
| Median of paired (on minus off) differences | −3.076 ms |
| Pairs slower with analytics | 7 of 16 |

The median of differences answers a different question from the difference of medians. These short measurements cannot establish a speedup or a bound on overhead. Receiver identity and analytics mode are confounded. Both processes shared the same host and optional services, and other verification work was running.

### What does a receipt lookup cost?

The separate outage rehearsal reloaded the same receiver with analytics off, then on. In each mode it discarded four warm-ups and timed 20 receipt replays. The medians were 77.309 and 80.343 ms respectively. The nearest-rank p95 values were 100.209 and 122.625 ms. These are sequential, order-dependent observations of a read/replay path. They measure neither fresh permit issuance nor sustained throughput.

No existing PQC performance threshold was relaxed. These diagnostics do not replace the longer original signed-admission load campaign.

## 3 · Visual evidence

[Desktop overview](overview-1440.png) · [Mobile overview](overview-390.png) · [Desktop case](review-1440.png) · [Mobile case](review-390.png) · [Desktop search](events-1440.png) · [Mobile search](events-390.png)

The demo screenshots were captured from the running, isolated local application. The operator dashboard import returned eight saved objects. A separate local browser check rendered the six panel titles. The synthetic Kibana profile is not intended for public deployment.
