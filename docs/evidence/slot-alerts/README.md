# Slot alerts · local observations, 15 December 2026

**Question.** Can two subscribers learn that a time has opened up if Kafka is unavailable when the owner cancels? Can a receiver resume after the inbox transaction fails?

## What happened

A member cancelled a confirmed booking while the broker was stopped. PostgreSQL committed the cancellation and retained one release for two watchers. Both authenticated clients eventually saw the time open. A separate disposable fixture retained a watch across removal and recreation of the entire Compose stack, with the volumes preserved.

[Reproduce the trials](../../SLOT_ALERTS.md#verification) · [Data contract](../../SLOT_ALERTS.md#data-contract) · [Desktop](../../images/slotkeeper-alerts-desktop.png) · [Mobile](../../images/slotkeeper-alerts-mobile.png)

## Two separate runs

| Run | Scheduled span | Cycles passed | Observations | Min | Median | Max |
| --- | ---: | ---: | ---: | ---: | ---: | ---: |
| [A · development snapshot](early.jsonl) | 100 min | 21 / 21 | 42 | 527 ms | 555 ms | 31,030 ms |
| [B · completed application](completed.jsonl) | 40 min | 9 / 9 | 18 | 531 ms | 589.5 ms | 1,080 ms |

Run A started on a development snapshot before the final web UI, availability hint, disabled-dismissal guard and bounded retirement of past alerts. It exercised the same Kafka workers and release handoff as the finished version. Run B used the completed app and the committed observation driver. Its isolated volumes had previously served the browser and restart trials. Its inbox and outbox were empty at the start. Only A included a deliberate outage and a change of consumer count.

A cycle uses three real HTTP sessions. The owner takes a signed hold. Two subscribers each submit the same watch twice and must receive one stable identity per subscriber. Each client verifies the original watch, observes the correct released slot, dismisses the alert and checks its removal. The owner checks the terminal state. The driver rotates through cancellation, real two-minute expiry and cancellation after confirmation. Starts are scheduled five minutes apart. No approval allowance or expiry duration was changed.

The units are milliseconds from the cancellation response, or from the end of the remaining hold time estimated using the server clock. A client polls immediately and then waits 500 ms between reads. The browser has its own five-second refresh while active with a watch. The figures include HTTP, scheduling and polling. They measure neither Kafka transit alone nor browser rendering. Samples from the same release share most of their path. This low-rate functional exercise cannot support a throughput estimate, an availability guarantee or a production latency target.

### Broker interruption in A, cycle 3

All timestamps are UTC. The database counts below refer to queued releases and undelivered watches.

| Time | Observation |
| --- | --- |
| 14:34:33 | Test broker stopped |
| 14:35:08 | Both clients watching |
| 14:35:13.122 | Cancellation persisted, one queued release, two undelivered watches |
| 14:35:13.613 | Broker restarted |
| 14:35:36 | One queued release, two undelivered watches |
| 14:35:40 | Cycle complete. Clients observed the opening after 31,030 and 30,828 ms |
| 14:35:41 | Zero queued releases, zero undelivered watches |

The publisher claims an event for 30 seconds before sending. A failed send leaves that lease in place. The gap between broker recovery and the next delivery is consistent with the lease. This single observation cannot attribute every millisecond to one component. Both slow samples are included in the A summary.

### Partition reassignment in A

The Kafka consumer group was sampled using the broker's group description command. Offsets below follow partitions 0, 1 and 2. At every listed snapshot committed offsets matched the respective partition ends.

| UTC | Consumers | Committed offsets | Observation |
| --- | ---: | --- | --- |
| 14:56:59 | 2 | 0 / 0 / 7 | One receiver owned partitions 0 and 1, the other owned partition 2 |
| 15:02:23 | 2 | 0 / 0 / 8 | Progress on partition 2 |
| 15:12:40 | 2 | 1 / 0 / 9 | Progress on partition 0 |
| 15:36:23 | 2 | 6 / 0 / 9 | Fifteen completed cycles |
| 15:36:37 | 1 | 6 / 0 / 9 | Remaining receiver owned all three partitions after a graceful stop |
| 16:05:19 | 1 | 12 / 0 / 9 | Six more cycles completed with one receiver |

The final A database counts were 21 hold events, seven confirmations, 14 cancellations and seven expirations. Run B added nine holds, three confirmations, six cancellations and three expirations above its previous six holds and six cancellations. Both runs ended with zero watches after dismissal and zero queued releases.

These snapshots show assignment and catch-up at sample times. They cannot rule out transient lag. The driver reuses the same slot within a day, so the partition distribution is intentionally uneven.

### Separate restart and rebooking drill on the completed app

1. Stop only the disposable broker. Register a watch and cancel the hold. The API showed `PENDING`. Counts for queued, undelivered and delivered were **1 / 1 / 0**.
2. Run the normal launcher shutdown. Check that the project containers are gone and that its own database and broker volumes remain. Start the project again and sign in with a fresh session.
3. The same watch ID, room and start time appeared as `OPEN`. Counts were **0 / 0 / 1**.
4. A third member took a hold and the watch changed to `TAKEN`. Re-arming returned a fresh watch ID. Dismissing the previous ID returned 404 and left the new watch intact.
5. The third member released the hold. The new watch became `OPEN`. Dismissal left **0 / 0 / 0**.

### Automated verification

The Java and web suites ran locally at `b0fa740`. A clean strict Gradle run executed all 86 tasks with the build cache disabled. The contention output path was redirected to preserve earlier evidence. The report checker was added at `d6acf8d`. Browser observations used the same product code. Remote CI was not run.

| Check | Result |
| --- | --- |
| Java XML results | 248 passed, zero failures, errors or skips |
| Web tests and production build | 40 passed, TypeScript and Vite passed |
| Packaged application | Seven frontend files matched the built assets byte for byte. The executable contained the Kafka client and V005 migration, with no Testcontainers libraries |
| Chromium | Two alert journeys and eight existing signed-path cases passed across desktop and mobile |
| Local scripts | 16 launcher and 9 material checks passed. Six report checks passed |
| Database contention | Two processes and 100 requests yielded one created hold, 99 unavailable responses, one active assignment |
| Failed inbox write | Zero committed progress while a fixture constraint blocked the write. After recovery, one published record, one delivery and one committed offset |
| Kafka wire and replay | A separate consumer observed two canonical UUIDs with no custom headers. A malformed record and replay did not cause an additional delivery |

The isolated Kafka broker has replication factor one. The durable queue needs PostgreSQL to remain intact. The inbox displays current availability, and a member must still choose to book. No test establishes delivery before another member takes the time.

### Clean archive recheck

The additional Git archive check at `003ef89` **failed** during JUnit teardown. The 74 application integration cases had finished, but Windows still held a handle to the test issuer's temporary log. That run remains a failure. The test fixture now checks for process exit and retries deletion of its own temporary log for up to three seconds. A persistent error fails the suite.

A fresh archive of `446751b` passed all 74 application integration cases and 15 application unit cases, with zero skips, errors or failures. All 22 Gradle tasks executed without the build cache. Packaging, Javadoc, formatting, both observation reports and six report checks passed. This was an application recheck. The earlier full multi-module result is listed separately above.

## Check the observations

Run from the repository root with Node.js 24.14+. The two files contain only cycle numbers, modes, stage, outcome, timestamps and client durations. The checker verifies structure and completeness. It cannot certify provenance.

```sh
node scripts/slot-alerts-report.mjs 21 docs/evidence/slot-alerts/early.jsonl
node scripts/slot-alerts-report.mjs 9 docs/evidence/slot-alerts/completed.jsonl
node --test scripts/tests/slot-alerts-report.test.mjs
```
